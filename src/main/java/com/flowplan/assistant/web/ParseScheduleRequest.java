package com.flowplan.assistant.web;

/**
 * Câu Gõ nhanh cần phân tích. {@code baseDate} là hôm nay của client (mốc cho "ngày mai", "thứ 6"…);
 * {@code defaultDate} là ngày đang xem, dùng khi câu không nói ngày.
 */
public record ParseScheduleRequest(String text, String baseDate, String defaultDate) {

    static final ParseScheduleRequest EMPTY = new ParseScheduleRequest(null, null, null);
}
