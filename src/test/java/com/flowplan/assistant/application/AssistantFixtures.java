package com.flowplan.assistant.application;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.UserCalendar;
import java.util.List;

/** Dữ liệu mẫu dùng chung cho test trợ lý lịch (ARCH-07). Tuần mẫu bắt đầu thứ Hai 2026-12-07. */
final class AssistantFixtures {

    static final String MONDAY = "2026-12-07";
    static final List<UserCalendar> CALENDARS =
            List.of(new UserCalendar("cal-work", "Công việc", "#0284C7", true, true));

    private AssistantFixtures() {}

    static CalendarItem event(String id, String date, String start, String end) {
        CalendarItem item = new CalendarItem();
        item.setId(id);
        item.setKind("event");
        item.setTitle("Việc " + id);
        item.setCalendarId("cal-work");
        item.setStartDate(date);
        item.setEndDate(date);
        item.setStartTime(start);
        item.setEndTime(end);
        return item;
    }
}
