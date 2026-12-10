package com.flowplan.schedule.application;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ExpandedOccurrence;
import com.flowplan.schedule.domain.Recurrence;
import com.flowplan.schedule.domain.TimeRange;
import com.flowplan.schedule.domain.UserCalendar;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Động cơ xử lý ngày/giờ, tiêu đề kỳ theo 5 chế độ xem, quy tắc lặp lại (recurrence)
 * và bung sự kiện nhiều ngày phía Backend.
 */
public class CalendarEngineService {

    /** Giới hạn số ngày quét cho một chuỗi lặp trong một lần bung (chặn vòng lặp quá dài). */
    private static final int MAX_SCAN_DAYS = 500;

    public static final String[] WEEKDAY_LABELS_FULL = {
        "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"
    };

    public static LocalDate parseDate(String dateStr) {
        return LocalDate.parse(dateStr.trim());
    }

    public static String formatDate(LocalDate date) {
        return date.toString(); // ISO YYYY-MM-DD
    }

    public static String addDays(String dateStr, int delta) {
        return formatDate(parseDate(dateStr).plusDays(delta));
    }

    public static String addMonths(String dateStr, int delta) {
        return formatDate(parseDate(dateStr).plusMonths(delta));
    }

    public static int diffDays(String startStr, String endStr) {
        return (int) ChronoUnit.DAYS.between(parseDate(startStr), parseDate(endStr));
    }

    /**
     * Thứ 2 = 0, Thứ 3 = 1, ..., Chủ Nhật = 6.
     */
    public static int getMondayIndex(String dateStr) {
        DayOfWeek dow = parseDate(dateStr).getDayOfWeek();
        return dow.getValue() - 1;
    }

    public static String getStartOfWeek(String dateStr) {
        return addDays(dateStr, -getMondayIndex(dateStr));
    }

    public static String minutesToTimeStr(int totalMins) {
        return TimeRange.format(totalMins);
    }

    public String resolveItemColor(CalendarItem item, List<UserCalendar> calendars) {
        if (item.getColorOverride() != null && !item.getColorOverride().isBlank()) {
            return item.getColorOverride();
        }
        for (UserCalendar cal : calendars) {
            if (cal.getId().equals(item.getCalendarId())) {
                return cal.getColor();
            }
        }
        return "#0284C7";
    }

    /** Như {@link #expandItemsInRange(List, List, LocalDate, LocalDate)} với ngày dạng "YYYY-MM-DD". */
    public List<ExpandedOccurrence> expandItemsInRange(
            List<CalendarItem> items, List<UserCalendar> calendars, String rangeStart, String rangeEnd) {
        return expandItemsInRange(items, calendars, parseDate(rangeStart), parseDate(rangeEnd));
    }

    /**
     * Bung toàn bộ sự kiện / việc cần làm (gồm cả lịch nhiều ngày và lịch lặp) xuất hiện trong khoảng [from, to] (gồm
     * hai đầu). Tính bằng {@link LocalDate} và {@link Recurrence} (ARCH-08), không so sánh chuỗi ngày.
     */
    public List<ExpandedOccurrence> expandItemsInRange(
            List<CalendarItem> items, List<UserCalendar> calendars, LocalDate from, LocalDate to) {
        Set<String> visibleCalIds = new HashSet<>();
        for (UserCalendar cal : calendars) {
            if (cal.isVisible()) {
                visibleCalIds.add(cal.getId());
            }
        }

        List<ExpandedOccurrence> results = new ArrayList<>();
        for (CalendarItem item : items) {
            if (visibleCalIds.contains(item.getCalendarId())) {
                expandItem(item, resolveItemColor(item, calendars), from, to, results);
            }
        }
        return results;
    }

    private static void expandItem(
            CalendarItem item, String color, LocalDate from, LocalDate to, List<ExpandedOccurrence> out) {
        LocalDate start = item.startDay();
        LocalDate end = item.endDay();
        int spanDays = (int) Math.max(0, ChronoUnit.DAYS.between(start, end));
        List<String> excluded = item.getExcludedDates();
        Recurrence rule = item.recurrenceRule();

        if (rule == Recurrence.NONE) {
            if (end.isBefore(from) || start.isAfter(to)) {
                return;
            }
            if (excluded.isEmpty() || spanDays == 0) {
                if (!excluded.contains(start.toString())) {
                    out.add(occurrence(item, start, end, color, item.isCompleted()));
                }
                return;
            }
            // Sự kiện nhiều ngày có ngày bị tách riêng (EXDATE): chỉ bung các ngày còn lại
            LocalDate last = end.isAfter(to) ? to : end;
            for (LocalDate day = start.isBefore(from) ? from : start; !day.isAfter(last); day = day.plusDays(1)) {
                if (!excluded.contains(day.toString())) {
                    out.add(occurrence(item, day, day, color, isDone(item, day)));
                }
            }
            return;
        }

        LocalDate hardEnd =
                item.recurrenceUntilDay().filter(until -> until.isBefore(to)).orElse(to);
        LocalDate searchFrom = from.minusDays(spanDays);
        int safety = 0;
        for (LocalDate day = start.isAfter(searchFrom) ? start : searchFrom;
                !day.isAfter(hardEnd) && safety < MAX_SCAN_DAYS;
                day = day.plusDays(1), safety++) {
            if (!rule.matches(start, day) || excluded.contains(day.toString())) {
                continue;
            }
            LocalDate occEnd = day.plusDays(spanDays);
            if (!occEnd.isBefore(from) && !day.isAfter(to)) {
                out.add(occurrence(item, day, occEnd, color, isDone(item, day)));
            }
        }
    }

    private static boolean isDone(CalendarItem item, LocalDate day) {
        return item.isCompleted() || item.getCompletedDates().contains(day.toString());
    }

    private static ExpandedOccurrence occurrence(
            CalendarItem item, LocalDate start, LocalDate end, String color, boolean completed) {
        return new ExpandedOccurrence(
                item.getId() + "__" + start, item, start.toString(), end.toString(), color, completed);
    }
}
