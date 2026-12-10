package com.flowplan.assistant.web;

import com.flowplan.assistant.domain.WeeklyTimeDna;
import java.util.List;

/** Thống kê tuần (Time DNA): thời gian theo bộ lịch, ngày bận nhất, ngày quá tải, các xung đột. */
public record WeeklyInsightsDto(
        String weekStart,
        String weekEnd,
        int totalMinutes,
        List<CalendarShareDto> byCalendar,
        DaySummaryDto busiestDay,
        List<DaySummaryDto> overloadedDays,
        List<ConflictDto> conflicts) {

    public static WeeklyInsightsDto from(WeeklyTimeDna dna) {
        return new WeeklyInsightsDto(
                dna.getWeekStart(),
                dna.getWeekEnd(),
                dna.getTotalMinutes(),
                dna.getByCalendar().stream().map(CalendarShareDto::from).toList(),
                DaySummaryDto.from(dna.getBusiestDay()),
                dna.getOverloadedDays().stream().map(DaySummaryDto::from).toList(),
                dna.getConflicts().stream().map(ConflictDto::from).toList());
    }
}
