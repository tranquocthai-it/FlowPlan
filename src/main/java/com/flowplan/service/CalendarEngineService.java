package com.flowplan.service;

import com.flowplan.model.CalendarItem;
import com.flowplan.model.ExpandedOccurrence;
import com.flowplan.model.UserCalendar;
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

    public static int parseTimeToMinutes(String timeStr, int fallback) {
        if (timeStr == null || timeStr.isBlank()) {
            return fallback;
        }
        String[] parts = timeStr.trim().split(":");
        if (parts.length != 2) {
            return fallback;
        }
        try {
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            return h * 60 + m;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public static String minutesToTimeStr(int totalMins) {
        int clamped = Math.max(0, Math.min(23 * 60 + 59, totalMins));
        int h = clamped / 60;
        int m = clamped % 60;
        return String.format("%02d:%02d", h, m);
    }

    public String getRecurrenceLabel(String freq, String startDate) {
        LocalDate dt = parseDate(startDate);
        String weekday = WEEKDAY_LABELS_FULL[getMondayIndex(startDate)];
        int day = dt.getDayOfMonth();
        int month = dt.getMonthValue();

        return switch (freq == null ? "none" : freq) {
            case "daily" -> "Hằng ngày";
            case "weekly" -> "Hằng tuần vào " + weekday;
            case "weekdays" -> "Mọi ngày trong tuần (Thứ 2 – Thứ 6)";
            case "monthly" -> "Hằng tháng vào ngày " + day;
            case "yearly" -> "Hằng năm vào ngày " + day + " tháng " + month;
            default -> "Không lặp lại";
        };
    }

    public String getReminderLabel(int minutes) {
        return switch (minutes) {
            case 0 -> "Đúng giờ sự kiện";
            case 5 -> "5 phút trước";
            case 10 -> "10 phút trước";
            case 15 -> "15 phút trước";
            case 30 -> "30 phút trước";
            case 60 -> "1 giờ trước";
            case 120 -> "2 giờ trước";
            case 1440 -> "1 ngày trước";
            default -> {
                if (minutes >= 1440) {
                    yield Math.round(minutes / 1440.0) + " ngày trước";
                }
                if (minutes >= 60) {
                    yield Math.round(minutes / 60.0) + " giờ trước";
                }
                yield minutes + " phút trước";
            }
        };
    }

    public String formatHeaderPeriodTitle(String viewMode, String selectedDate) {
        LocalDate dt = parseDate(selectedDate);
        int m = dt.getMonthValue();
        int y = dt.getYear();

        if ("year".equals(viewMode)) {
            return String.valueOf(y);
        }
        if ("day".equals(viewMode)) {
            return dt.getDayOfMonth() + " tháng " + m + ", " + y;
        }
        if ("week".equals(viewMode)) {
            LocalDate start = parseDate(getStartOfWeek(selectedDate));
            LocalDate end = start.plusDays(6);
            int sm = start.getMonthValue();
            int em = end.getMonthValue();
            if (start.getYear() != end.getYear()) {
                return "Thg " + sm + " " + start.getYear() + " – Thg " + em + " " + end.getYear();
            }
            if (sm != em) {
                return "Tháng " + sm + " – Tháng " + em + ", " + y;
            }
            return "Tháng " + sm + ", " + y;
        }
        return "Tháng " + m + ", " + y;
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

    /**
     * Bung toàn bộ sự kiện/việc cần làm (gồm cả lịch nhiều ngày và lịch lặp)
     * xuất hiện trong khoảng [rangeStart, rangeEnd] (inclusive).
     */
    public List<ExpandedOccurrence> expandItemsInRange(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String rangeStart,
            String rangeEnd
    ) {
        Set<String> visibleCalIds = new HashSet<>();
        for (UserCalendar cal : calendars) {
            if (cal.isVisible()) {
                visibleCalIds.add(cal.getId());
            }
        }

        List<ExpandedOccurrence> results = new ArrayList<>();

        for (CalendarItem item : items) {
            if (!visibleCalIds.contains(item.getCalendarId())) {
                continue;
            }

            String endDate = (item.getEndDate() != null && !item.getEndDate().isBlank())
                    ? item.getEndDate()
                    : item.getStartDate();
            int spanDays = Math.max(0, diffDays(item.getStartDate(), endDate));
            String color = resolveItemColor(item, calendars);

            if ("none".equals(item.getRecurrence())) {
                if (endDate.compareTo(rangeStart) >= 0 && item.getStartDate().compareTo(rangeEnd) <= 0) {
                    List<String> excluded = item.getExcludedDates();
                    if (excluded.isEmpty() || spanDays == 0) {
                        if (!excluded.contains(item.getStartDate())) {
                            results.add(new ExpandedOccurrence(
                                    item.getId() + "__" + item.getStartDate(),
                                    item,
                                    item.getStartDate(),
                                    endDate,
                                    color,
                                    item.isCompleted()
                            ));
                        }
                    } else {
                        // Sự kiện nhiều ngày có ngày bị tách riêng (EXDATE): chỉ bung các ngày còn lại
                        String cur = item.getStartDate().compareTo(rangeStart) < 0 ? rangeStart : item.getStartDate();
                        String last = endDate.compareTo(rangeEnd) > 0 ? rangeEnd : endDate;
                        int guard = 0;
                        while (cur.compareTo(last) <= 0 && guard < 366) {
                            guard++;
                            if (!excluded.contains(cur)) {
                                boolean done = item.getCompletedDates().contains(cur) || item.isCompleted();
                                results.add(new ExpandedOccurrence(
                                        item.getId() + "__" + cur,
                                        item,
                                        cur,
                                        cur,
                                        color,
                                        done
                                ));
                            }
                            cur = addDays(cur, 1);
                        }
                    }
                }
                continue;
            }

            String hardEnd = (item.getRecurrenceUntil() != null
                    && !item.getRecurrenceUntil().isBlank()
                    && item.getRecurrenceUntil().compareTo(rangeEnd) < 0)
                    ? item.getRecurrenceUntil()
                    : rangeEnd;

            if (item.getStartDate().compareTo(hardEnd) > 0) {
                continue;
            }

            String searchFrom = addDays(rangeStart, -spanDays);
            String iterStart = item.getStartDate().compareTo(searchFrom) > 0 ? item.getStartDate() : searchFrom;
            LocalDate baseDt = parseDate(item.getStartDate());
            DayOfWeek baseDow = baseDt.getDayOfWeek();
            int baseDayOfMonth = baseDt.getDayOfMonth();
            int baseMonth = baseDt.getMonthValue();

            String curStr = iterStart;
            int safety = 0;
            while (curStr.compareTo(hardEnd) <= 0 && safety < 500) {
                safety++;
                LocalDate curDt = parseDate(curStr);
                boolean matches = switch (item.getRecurrence()) {
                    case "daily" -> true;
                    case "weekly" -> curDt.getDayOfWeek() == baseDow;
                    case "weekdays" -> curDt.getDayOfWeek().getValue() >= 1 && curDt.getDayOfWeek().getValue() <= 5;
                    case "monthly" -> curDt.getDayOfMonth() == baseDayOfMonth;
                    case "yearly" -> curDt.getMonthValue() == baseMonth && curDt.getDayOfMonth() == baseDayOfMonth;
                    default -> false;
                };

                if (matches && !item.getExcludedDates().contains(curStr)) {
                    String occEnd = addDays(curStr, spanDays);
                    if (occEnd.compareTo(rangeStart) >= 0 && curStr.compareTo(rangeEnd) <= 0) {
                        boolean isCompleted = item.getCompletedDates().contains(curStr) || item.isCompleted();
                        results.add(new ExpandedOccurrence(
                                item.getId() + "__" + curStr,
                                item,
                                curStr,
                                occEnd,
                                color,
                                isCompleted
                        ));
                    }
                }
                curStr = addDays(curStr, 1);
            }
        }

        return results;
    }
}
