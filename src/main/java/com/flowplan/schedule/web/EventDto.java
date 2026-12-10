package com.flowplan.schedule.web;

import com.flowplan.schedule.domain.CalendarItem;
import java.util.List;

/** Sự kiện hoặc việc cần làm trả về từ API v1 (schema {@code EventDto} trong {@code openapi.yaml}). */
public record EventDto(
        String id,
        String kind,
        String title,
        String calendarId,
        String colorOverride,
        boolean allDay,
        String startDate,
        String endDate,
        String startTime,
        String endTime,
        String recurrence,
        String recurrenceUntil,
        String location,
        String videoLink,
        List<String> guests,
        List<Integer> reminders,
        String availability,
        String visibility,
        String description,
        boolean completed,
        List<String> completedDates,
        List<String> excludedDates,
        Integer version) {

    public static EventDto from(CalendarItem item) {
        return new EventDto(
                item.getId(),
                item.getKind(),
                item.getTitle(),
                item.getCalendarId(),
                item.getColorOverride(),
                item.isAllDay(),
                item.getStartDate(),
                item.getEndDate(),
                item.getStartTime(),
                item.getEndTime(),
                item.getRecurrence(),
                item.getRecurrenceUntil(),
                item.getLocation(),
                item.getVideoLink(),
                List.copyOf(item.getGuests()),
                List.copyOf(item.getReminders()),
                item.getAvailability(),
                item.getVisibility(),
                item.getDescription(),
                item.isCompleted(),
                List.copyOf(item.getCompletedDates()),
                List.copyOf(item.getExcludedDates()),
                item.getVersion());
    }
}
