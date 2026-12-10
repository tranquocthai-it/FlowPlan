package com.flowplan.assistant.web;

import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.schedule.web.EventDto;
import java.util.List;

/** Kết quả phân tích câu Gõ nhanh; {@code conflict} là sự kiện bị trùng giờ (nếu có). */
public record ParsedScheduleDto(
        String title,
        String kind,
        String startDate,
        String endDate,
        String startTime,
        String endTime,
        boolean allDay,
        String recurrence,
        String location,
        String suggestedCalendarId,
        List<String> confidenceNotes,
        EventDto conflict) {

    public static ParsedScheduleDto from(ParsedSchedule parsed) {
        return new ParsedScheduleDto(
                parsed.getTitle(),
                parsed.getKind(),
                parsed.getStartDate(),
                parsed.getEndDate(),
                parsed.getStartTime(),
                parsed.getEndTime(),
                parsed.isAllDay(),
                parsed.getRecurrence(),
                parsed.getLocation(),
                parsed.getSuggestedCalendarId(),
                List.copyOf(parsed.getConfidenceNotes()),
                parsed.getConflictItem() == null ? null : EventDto.from(parsed.getConflictItem()));
    }
}
