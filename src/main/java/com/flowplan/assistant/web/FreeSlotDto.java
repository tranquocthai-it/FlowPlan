package com.flowplan.assistant.web;

import com.flowplan.assistant.domain.FreeSlot;

/** Một khung giờ trống gợi ý; {@code period} là morning, afternoon hoặc evening. */
public record FreeSlotDto(
        String date, String weekdayLabel, String startTime, String endTime, int freeMinutes, String period) {

    public static FreeSlotDto from(FreeSlot slot) {
        return new FreeSlotDto(
                slot.getDateStr(),
                slot.getWeekdayLabel(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getFreeMinutes(),
                slot.getPeriod());
    }
}
