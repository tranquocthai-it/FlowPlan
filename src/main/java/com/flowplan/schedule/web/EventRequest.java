package com.flowplan.schedule.web;

import com.flowplan.schedule.domain.CalendarItem;
import java.util.List;

/**
 * Dữ liệu client gửi khi tạo ({@code POST}) hoặc thay ({@code PUT}) một sự kiện. Trường bỏ trống lấy giá trị mặc
 * định. {@code id}, {@code completed}, {@code completedDates}, {@code excludedDates} chỉ dùng khi tạo (Hoàn tác xóa
 * tạo lại đúng sự kiện cũ, ARCH-11; mã đang tồn tại thì 409);
 * khi thay, server giữ giá trị đang lưu, đổi qua toggle-complete và exclusions. {@code version} (ARCH-09) là
 * version của bản client đã đọc: khi thay, server từ chối (409) nếu bản đang lưu đã khác; bỏ trống thì ghi đè.
 */
public record EventRequest(
        String id,
        String kind,
        String title,
        String calendarId,
        String colorOverride,
        Boolean allDay,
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
        Boolean completed,
        List<String> completedDates,
        List<String> excludedDates,
        Integer version) {

    static final EventRequest EMPTY = new EventRequest(
            null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null);

    /** Sự kiện mới với giá trị mặc định của model, ghi đè bằng các trường client gửi. */
    CalendarItem toNewItem() {
        CalendarItem item = new CalendarItem();
        item.setId(id);
        if (kind != null) item.setKind(kind);
        item.setTitle(title);
        if (calendarId != null) item.setCalendarId(calendarId);
        item.setColorOverride(colorOverride);
        if (allDay != null) item.setAllDay(allDay);
        item.setStartDate(startDate);
        item.setEndDate(endDate);
        if (startTime != null) item.setStartTime(startTime);
        if (endTime != null) item.setEndTime(endTime);
        if (recurrence != null) item.setRecurrence(recurrence);
        item.setRecurrenceUntil(recurrenceUntil);
        if (location != null) item.setLocation(location);
        if (videoLink != null) item.setVideoLink(videoLink);
        if (guests != null) item.setGuests(guests);
        if (reminders != null) item.setReminders(reminders);
        if (availability != null) item.setAvailability(availability);
        if (visibility != null) item.setVisibility(visibility);
        if (description != null) item.setDescription(description);
        if (completed != null) item.setCompleted(completed);
        if (completedDates != null) item.setCompletedDates(completedDates);
        if (excludedDates != null) item.setExcludedDates(excludedDates);
        return item;
    }

    /** Thay toàn bộ nội dung sự kiện, giữ trạng thái hoàn thành và ngày ngoại lệ của bản đang lưu. */
    CalendarItem toReplacementOf(CalendarItem existing) {
        CalendarItem item = toNewItem();
        item.setId(existing.getId());
        item.setCompleted(existing.isCompleted());
        item.setCompletedDates(existing.getCompletedDates());
        item.setExcludedDates(existing.getExcludedDates());
        item.setVersion(version);
        return item;
    }
}
