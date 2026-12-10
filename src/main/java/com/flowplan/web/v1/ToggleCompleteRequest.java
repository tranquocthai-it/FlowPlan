package com.flowplan.web.v1;

/** Đánh dấu hoàn thành; với việc lặp lại, {@code occurrenceDate} là ngày cần đánh dấu. */
public record ToggleCompleteRequest(String occurrenceDate) {

    static final ToggleCompleteRequest EMPTY = new ToggleCompleteRequest(null);
}
