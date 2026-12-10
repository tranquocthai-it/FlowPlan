package com.flowplan.assistant.application;

import com.flowplan.assistant.domain.FreeSlot;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ExpandedOccurrence;
import com.flowplan.schedule.domain.UserCalendar;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Gợi ý khe rảnh trong tuần và khung giờ gỡ xung đột 1 chạm (TC-STUDIO-07, TC-STUDIO-08; ARCH-07). */
public class FreeSlotFinder {

    private final CalendarEngineService engine;

    public FreeSlotFinder(CalendarEngineService engine) {
        this.engine = engine;
    }

    /**
     * Quét tự động các khe rảnh đẹp nhất trong tuần theo thời lượng và buổi ưu tiên.
     */
    public List<FreeSlot> findBestFreeSlots(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String selectedDate,
            int durationMins,
            String preferredPeriod) {
        String weekStart = CalendarEngineService.getStartOfWeek(selectedDate);
        String weekEnd = CalendarEngineService.addDays(weekStart, 6);
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(items, calendars, weekStart, weekEnd);

        int winStart;
        int winEnd;
        switch (preferredPeriod == null ? "all" : preferredPeriod) {
            case "morning" -> {
                winStart = 7 * 60 + 30;
                winEnd = 12 * 60;
            }
            case "afternoon" -> {
                winStart = 13 * 60;
                winEnd = 18 * 60;
            }
            case "evening" -> {
                winStart = 18 * 60;
                winEnd = 22 * 60;
            }
            default -> {
                winStart = 8 * 60;
                winEnd = 21 * 60;
            }
        }

        List<FreeSlot> suggestions = new ArrayList<>();

        for (int i = 0; i < 7; i++) {
            String dateStr = CalendarEngineService.addDays(weekStart, i);
            if (dateStr.compareTo(selectedDate) < 0) {
                continue;
            }

            List<int[]> busyIntervals = new ArrayList<>();
            for (ExpandedOccurrence o : occs) {
                if (o.getOccurrenceStartDate().compareTo(dateStr) <= 0
                        && dateStr.compareTo(o.getOccurrenceEndDate()) <= 0) {
                    int s = CalendarEngineService.parseTimeToMinutes(o.getItem().getStartTime(), 9 * 60);
                    int e = Math.max(
                            s + 15,
                            CalendarEngineService.parseTimeToMinutes(o.getItem().getEndTime(), s + 60));
                    busyIntervals.add(new int[] {s, e});
                }
            }
            busyIntervals.sort(Comparator.comparingInt(a -> a[0]));

            List<int[]> merged = new ArrayList<>();
            for (int[] interval : busyIntervals) {
                if (merged.isEmpty() || interval[0] > merged.get(merged.size() - 1)[1]) {
                    merged.add(new int[] {interval[0], interval[1]});
                } else {
                    int[] last = merged.get(merged.size() - 1);
                    last[1] = Math.max(last[1], interval[1]);
                }
            }

            int cursor = winStart;
            String weekdayLabel = CalendarEngineService.WEEKDAY_LABELS_FULL[i] + ", " + dateStr.substring(8, 10) + "/"
                    + dateStr.substring(5, 7);

            for (int[] busy : merged) {
                if (busy[0] > cursor) {
                    pushGap(suggestions, dateStr, weekdayLabel, cursor, busy[0], winStart, winEnd, durationMins);
                }
                cursor = Math.max(cursor, busy[1]);
            }
            if (winEnd > cursor) {
                pushGap(suggestions, dateStr, weekdayLabel, cursor, winEnd, winStart, winEnd, durationMins);
            }
        }

        return suggestions.size() > 8 ? new ArrayList<>(suggestions.subList(0, 8)) : suggestions;
    }

    /**
     * Tìm khung giờ gần nhất không bị trùng trong cùng ngày để gỡ xung đột 1 chạm.
     */
    public String[] findNextNonConflictingSlot(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String dateStr,
            String targetItemId,
            int durationMins,
            int preferredStartMins) {
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(items, calendars, dateStr, dateStr);
        List<int[]> busy = new ArrayList<>();
        for (ExpandedOccurrence o : occs) {
            if (o.getItem().getId().equals(targetItemId)) {
                continue;
            }
            int s = CalendarEngineService.parseTimeToMinutes(o.getItem().getStartTime(), 9 * 60);
            int e = Math.max(
                    s + 15, CalendarEngineService.parseTimeToMinutes(o.getItem().getEndTime(), s + 60));
            busy.add(new int[] {s, e});
        }
        busy.sort(Comparator.comparingInt(a -> a[0]));

        for (int candidate = Math.max(7 * 60, preferredStartMins);
                candidate + durationMins <= 22 * 60;
                candidate += 15) {
            int end = candidate + durationMins;
            boolean collides = false;
            for (int[] b : busy) {
                if (candidate < b[1] && b[0] < end) {
                    collides = true;
                    break;
                }
            }
            if (!collides) {
                return new String[] {
                    CalendarEngineService.minutesToTimeStr(candidate), CalendarEngineService.minutesToTimeStr(end)
                };
            }
        }
        return null;
    }

    private void pushGap(
            List<FreeSlot> suggestions,
            String dateStr,
            String weekdayLabel,
            int gapStart,
            int gapEnd,
            int winStart,
            int winEnd,
            int durationMins) {
        int s = Math.max(gapStart, winStart);
        int e = Math.min(gapEnd, winEnd);
        if (e - s >= durationMins) {
            String period = s < 12 * 60 ? "morning" : (s < 18 * 60 ? "afternoon" : "evening");
            suggestions.add(new FreeSlot(
                    dateStr,
                    weekdayLabel,
                    CalendarEngineService.minutesToTimeStr(s),
                    CalendarEngineService.minutesToTimeStr(s + durationMins),
                    e - s,
                    period));
        }
    }
}
