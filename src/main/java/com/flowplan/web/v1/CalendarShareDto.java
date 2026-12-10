package com.flowplan.web.v1;

import com.flowplan.model.WeeklyTimeDna;

/** Thời gian trong tuần dành cho một bộ lịch. */
public record CalendarShareDto(String calendarId, String name, String color, int minutes, int percent, int count) {

    public static CalendarShareDto from(WeeklyTimeDna.CalendarBreakdown b) {
        return new CalendarShareDto(
                b.getCalendarId(), b.getName(), b.getColor(), b.getMinutes(), b.getPercent(), b.getCount());
    }
}
