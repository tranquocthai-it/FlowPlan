package com.flowplan.schedule.web;

/** Nhân bản một sự kiện; với sự kiện lặp, có thể chỉ định ngày của lần lặp cần nhân bản. */
public record DuplicateEventRequest(String occurrenceStartDate, String occurrenceEndDate) {

    static final DuplicateEventRequest EMPTY = new DuplicateEventRequest(null, null);
}
