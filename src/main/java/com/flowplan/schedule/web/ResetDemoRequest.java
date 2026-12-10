package com.flowplan.schedule.web;

/** Nạp lại dữ liệu mẫu quanh ngày {@code baseDate} (bỏ trống dùng mốc mặc định). */
public record ResetDemoRequest(String baseDate) {

    static final ResetDemoRequest EMPTY = new ResetDemoRequest(null);
}
