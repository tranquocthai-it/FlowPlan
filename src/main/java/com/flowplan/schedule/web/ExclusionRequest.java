package com.flowplan.schedule.web;

/** Bỏ một buổi của chuỗi lặp / sự kiện nhiều ngày; {@code date} là ngày của buổi đó (ARCH-11). */
public record ExclusionRequest(String date) {

    static final ExclusionRequest EMPTY = new ExclusionRequest(null);
}
