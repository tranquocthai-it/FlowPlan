package com.flowplan.web.v1;

import com.flowplan.model.WeeklyTimeDna;

/** Tổng số phút bận của một ngày. */
public record DaySummaryDto(String date, String label, int minutes) {

    public static DaySummaryDto from(WeeklyTimeDna.DaySummary day) {
        return day == null ? null : new DaySummaryDto(day.getDateStr(), day.getLabel(), day.getMinutes());
    }
}
