package com.flowplan.schedule.application;

import static org.testng.Assert.assertEquals;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ExpandedOccurrence;
import com.flowplan.schedule.domain.UserCalendar;
import java.util.List;
import org.testng.annotations.Test;

/** ARCH-08: chốt hành vi bung lịch lặp / nhiều ngày trước khi đổi sang kiểu ngày giờ (characterization test). */
public class CalendarEngineServiceTest {

    private final CalendarEngineService engine = new CalendarEngineService();
    private final List<UserCalendar> calendars = List.of(
            new UserCalendar("cal-work", "Công việc", "#0284C7", true, true),
            new UserCalendar("cal-hidden", "Ẩn", "#E11D48", false, false));

    @Test(description = "ARCH-08: sự kiện một ngày chỉ hiện khi nằm trong khoảng; bộ lịch ẩn không hiện")
    public void singleDayEventAndHiddenCalendar() {
        CalendarItem inside = item("a", "2026-12-08", "2026-12-08", "none");
        CalendarItem outside = item("b", "2026-12-20", "2026-12-20", "none");
        CalendarItem hidden = item("c", "2026-12-08", "2026-12-08", "none");
        hidden.setCalendarId("cal-hidden");

        assertEquals(starts(List.of(inside, outside, hidden), "2026-12-07", "2026-12-13"), List.of("2026-12-08"));
    }

    @Test(description = "ARCH-08: sự kiện nhiều ngày bắt đầu trước khoảng vẫn hiện, giữ ngày bắt đầu và kết thúc thật")
    public void multiDayEventStartingBeforeRange() {
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(
                List.of(item("trip", "2026-12-05", "2026-12-09", "none")), calendars, "2026-12-07", "2026-12-13");

        assertEquals(occs.size(), 1);
        assertEquals(occs.get(0).getOccurrenceStartDate(), "2026-12-05");
        assertEquals(occs.get(0).getOccurrenceEndDate(), "2026-12-09");
    }

    @Test(description = "ARCH-08: sự kiện nhiều ngày có ngày bị tách riêng bung thành từng ngày còn lại")
    public void multiDayEventWithExcludedDay() {
        CalendarItem trip = item("trip", "2026-12-07", "2026-12-09", "none");
        trip.setExcludedDates(List.of("2026-12-08"));

        assertEquals(starts(List.of(trip), "2026-12-01", "2026-12-31"), List.of("2026-12-07", "2026-12-09"));
    }

    @Test(description = "ARCH-08: lặp hằng tuần bỏ ngày bị loại trừ; lặp ngày làm việc chỉ thứ 2 đến thứ 6")
    public void weeklyAndWeekdays() {
        CalendarItem weekly = item("w", "2026-12-01", "2026-12-01", "weekly");
        weekly.setExcludedDates(List.of("2026-12-08"));
        assertEquals(starts(List.of(weekly), "2026-12-01", "2026-12-21"), List.of("2026-12-01", "2026-12-15"));

        assertEquals(
                starts(List.of(item("wd", "2026-12-07", "2026-12-07", "weekdays")), "2026-12-07", "2026-12-13")
                        .size(),
                5);
    }

    @Test(description = "ARCH-08: lặp hằng tháng ngày 31 bỏ qua tháng không có ngày 31; lặp hằng năm đúng ngày")
    public void monthlyOn31stAndYearly() {
        assertEquals(
                starts(List.of(item("m", "2026-01-31", "2026-01-31", "monthly")), "2026-01-01", "2026-05-31"),
                List.of("2026-01-31", "2026-03-31", "2026-05-31"));
        assertEquals(
                starts(List.of(item("y", "2024-02-10", "2024-02-10", "yearly")), "2026-01-01", "2026-12-31"),
                List.of("2026-02-10"));
    }

    @Test(description = "ARCH-08: lặp dừng ở recurrenceUntil; ngày đã hoàn thành được đánh dấu")
    public void recurrenceUntilAndCompletedDates() {
        CalendarItem daily = item("d", "2026-12-07", "2026-12-07", "daily");
        daily.setRecurrenceUntil("2026-12-09");
        daily.setCompletedDates(List.of("2026-12-08"));

        List<ExpandedOccurrence> occs =
                engine.expandItemsInRange(List.of(daily), calendars, "2026-12-01", "2026-12-31");

        assertEquals(
                occs.stream().map(ExpandedOccurrence::getOccurrenceStartDate).toList(),
                List.of("2026-12-07", "2026-12-08", "2026-12-09"));
        assertEquals(occs.stream().map(ExpandedOccurrence::isCompleted).toList(), List.of(false, true, false));
    }

    private List<String> starts(List<CalendarItem> items, String from, String to) {
        return engine.expandItemsInRange(items, calendars, from, to).stream()
                .map(ExpandedOccurrence::getOccurrenceStartDate)
                .toList();
    }

    private static CalendarItem item(String id, String start, String end, String recurrence) {
        CalendarItem item = new CalendarItem();
        item.setId(id);
        item.setTitle("Mục " + id);
        item.setCalendarId("cal-work");
        item.setStartDate(start);
        item.setEndDate(end);
        item.setRecurrence(recurrence);
        return item;
    }
}
