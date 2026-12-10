package com.flowplan.web.v1;

/** Đổi màu bộ lịch; {@code color} dạng {@code #RRGGBB}. */
public record CalendarColorRequest(String color) {

    static final CalendarColorRequest EMPTY = new CalendarColorRequest(null);
}
