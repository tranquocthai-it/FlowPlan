package com.flowplan.schedule.web;

/** Tạo bộ lịch mới; {@code color} dạng {@code #RRGGBB}. */
public record CreateCalendarRequest(String name, String color) {

    static final CreateCalendarRequest EMPTY = new CreateCalendarRequest(null, null);
}
