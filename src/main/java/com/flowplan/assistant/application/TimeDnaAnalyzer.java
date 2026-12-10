package com.flowplan.assistant.application;

import com.flowplan.assistant.domain.TimeConflict;
import com.flowplan.assistant.domain.WeeklyTimeDna;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ExpandedOccurrence;
import com.flowplan.schedule.domain.UserCalendar;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Time DNA tuần: tổng thời lượng, phân bổ bộ lịch, ngày bận nhất, quá tải và xung đột (TC-STUDIO-06; ARCH-07). */
public class TimeDnaAnalyzer {

    private final CalendarEngineService engine;
    private final FreeSlotFinder slotFinder;

    public TimeDnaAnalyzer(CalendarEngineService engine, FreeSlotFinder slotFinder) {
        this.engine = engine;
        this.slotFinder = slotFinder;
    }

    /**
     * Phân tích Time DNA tuần hiện tại: tổng thời lượng, phân bổ bộ lịch, ngày bận nhất,
     * cảnh báo quá tải (>= 6 giờ/ngày) và danh sách cặp trùng khung giờ kèm gợi ý gỡ tự động.
     */
    public WeeklyTimeDna analyze(List<CalendarItem> items, List<UserCalendar> calendars, String selectedDate) {
        String weekStart = CalendarEngineService.getStartOfWeek(selectedDate);
        String weekEnd = CalendarEngineService.addDays(weekStart, 6);
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(items, calendars, weekStart, weekEnd);

        Map<String, Integer> calMinutes = new HashMap<>();
        Map<String, Integer> calCounts = new HashMap<>();
        Map<String, Integer> dayMinutes = new HashMap<>();
        Map<String, List<TimedSlot>> timedByDay = new HashMap<>();

        for (int i = 0; i < 7; i++) {
            String d = CalendarEngineService.addDays(weekStart, i);
            dayMinutes.put(d, 0);
            timedByDay.put(d, new ArrayList<>());
        }

        int totalMinutes = 0;

        for (ExpandedOccurrence occ : occs) {
            int s = CalendarEngineService.parseTimeToMinutes(occ.getItem().getStartTime(), 9 * 60);
            int rawE = CalendarEngineService.parseTimeToMinutes(occ.getItem().getEndTime(), s + 60);
            int e = Math.max(s + 15, rawE);
            int dur = e - s;

            String cur =
                    occ.getOccurrenceStartDate().compareTo(weekStart) < 0 ? weekStart : occ.getOccurrenceStartDate();
            String endDay = occ.getOccurrenceEndDate().compareTo(weekEnd) > 0 ? weekEnd : occ.getOccurrenceEndDate();
            int guard = 0;
            while (cur.compareTo(endDay) <= 0 && guard < 14) {
                guard++;
                totalMinutes += dur;
                calMinutes.merge(occ.getItem().getCalendarId(), dur, Integer::sum);
                calCounts.merge(occ.getItem().getCalendarId(), 1, Integer::sum);

                if (dayMinutes.containsKey(cur)) {
                    dayMinutes.put(cur, dayMinutes.get(cur) + dur);
                    timedByDay.get(cur).add(new TimedSlot(occ.getItem(), s, e));
                }
                cur = CalendarEngineService.addDays(cur, 1);
            }
        }

        List<WeeklyTimeDna.CalendarBreakdown> byCalendar = new ArrayList<>();
        for (UserCalendar c : calendars) {
            int m = calMinutes.getOrDefault(c.getId(), 0);
            if (c.isVisible() && m > 0) {
                int percent = totalMinutes > 0 ? (int) Math.round((m * 100.0) / totalMinutes) : 0;
                byCalendar.add(new WeeklyTimeDna.CalendarBreakdown(
                        c.getId(), c.getName(), c.getColor(), m, percent, calCounts.getOrDefault(c.getId(), 0)));
            }
        }
        byCalendar.sort(Comparator.comparingInt(WeeklyTimeDna.CalendarBreakdown::getMinutes)
                .reversed());

        WeeklyTimeDna.DaySummary busiestDay = null;
        List<WeeklyTimeDna.DaySummary> overloadedDays = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String d = CalendarEngineService.addDays(weekStart, i);
            int m = dayMinutes.getOrDefault(d, 0);
            String label = CalendarEngineService.WEEKDAY_LABELS_FULL[i] + " (" + d.substring(8, 10) + "/"
                    + d.substring(5, 7) + ")";
            if (busiestDay == null || m > busiestDay.getMinutes()) {
                busiestDay = new WeeklyTimeDna.DaySummary(d, label, m);
            }
            if (m >= 360) {
                overloadedDays.add(new WeeklyTimeDna.DaySummary(d, label, m));
            }
        }

        List<TimeConflict> conflicts = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String d = CalendarEngineService.addDays(weekStart, i);
            List<TimedSlot> list = timedByDay.getOrDefault(d, List.of());
            list.sort(Comparator.comparingInt(t -> t.start));
            for (int a = 0; a < list.size(); a++) {
                for (int b = a + 1; b < list.size(); b++) {
                    TimedSlot slotA = list.get(a);
                    TimedSlot slotB = list.get(b);
                    if (slotA.item.getId().equals(slotB.item.getId())) {
                        continue;
                    }
                    if (slotA.start < slotB.end && slotB.start < slotA.end) {
                        int durB = Math.max(30, slotB.end - slotB.start);
                        String[] suggestion = slotFinder.findNextNonConflictingSlot(
                                items, calendars, d, slotB.item.getId(), durB, slotA.end);
                        conflicts.add(new TimeConflict(
                                d,
                                slotA.item,
                                slotB.item,
                                CalendarEngineService.minutesToTimeStr(Math.max(slotA.start, slotB.start)),
                                CalendarEngineService.minutesToTimeStr(Math.min(slotA.end, slotB.end)),
                                suggestion != null ? suggestion[0] : null,
                                suggestion != null ? suggestion[1] : null));
                    }
                }
            }
        }

        WeeklyTimeDna dna = new WeeklyTimeDna();
        dna.setWeekStart(weekStart);
        dna.setWeekEnd(weekEnd);
        dna.setTotalMinutes(totalMinutes);
        dna.setByCalendar(byCalendar);
        dna.setBusiestDay((busiestDay != null && busiestDay.getMinutes() > 0) ? busiestDay : null);
        dna.setOverloadedDays(overloadedDays);
        dna.setConflicts(conflicts);
        return dna;
    }

    private record TimedSlot(CalendarItem item, int start, int end) {}
}
