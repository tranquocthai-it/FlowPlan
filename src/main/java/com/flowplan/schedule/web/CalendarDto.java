package com.flowplan.schedule.web;

import com.flowplan.schedule.domain.UserCalendar;

/** Bộ lịch trả về từ API v1 (schema {@code CalendarDto} trong {@code openapi.yaml}). */
public record CalendarDto(String id, String name, String color, boolean visible, boolean defaultCalendar) {

    public static CalendarDto from(UserCalendar calendar) {
        return new CalendarDto(
                calendar.getId(),
                calendar.getName(),
                calendar.getColor(),
                calendar.isVisible(),
                calendar.isDefaultCalendar());
    }
}
