package com.flowplan.schedule.web;

/** Dời hoặc đổi giờ một sự kiện. {@code originDate} là ngày của lần lặp được kéo (bỏ trống nếu không lặp). */
public record MoveEventRequest(String originDate, String startDate, String startTime, String endTime) {

    static final MoveEventRequest EMPTY = new MoveEventRequest(null, null, null, null);
}
