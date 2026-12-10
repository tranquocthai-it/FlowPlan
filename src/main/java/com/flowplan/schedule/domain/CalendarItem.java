package com.flowplan.schedule.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Thực thể đại diện cho một Sự kiện (event) hoặc Việc cần làm (task) trong FlowPlan Studio.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class CalendarItem {

    private String id;
    private String kind = "event"; // "event" | "task"
    private String title;
    private String calendarId = "cal-personal";
    private String colorOverride;
    private boolean allDay = false;
    private String startDate; // YYYY-MM-DD
    private String endDate; // YYYY-MM-DD (inclusive)
    private String startTime = "09:00"; // HH:mm
    private String endTime = "10:00"; // HH:mm
    private String recurrence = "none"; // none | daily | weekly | weekdays | monthly | yearly
    private String recurrenceUntil; // YYYY-MM-DD (tùy chọn)
    private String location = "";
    private String videoLink = "";
    private List<String> guests = new ArrayList<>();
    private List<Integer> reminders = new ArrayList<>();
    private String availability = "busy"; // busy | free
    private String visibility = "default"; // default | public | private
    private String description = "";
    private boolean completed = false;
    private List<String> completedDates = new ArrayList<>();
    private List<String> excludedDates =
            new ArrayList<>(); // Ngày tách riêng (EXDATE) khi dời 1 buổi khỏi chuỗi lặp/nhiều ngày
    private Integer version; // ARCH-09: khóa lạc quan; null = client không gửi (ghi đè không kiểm tra)

    public CalendarItem() {}

    public CalendarItem copy() {
        CalendarItem c = new CalendarItem();
        c.id = this.id;
        c.kind = this.kind;
        c.title = this.title;
        c.calendarId = this.calendarId;
        c.colorOverride = this.colorOverride;
        c.allDay = this.allDay;
        c.startDate = this.startDate;
        c.endDate = this.endDate;
        c.startTime = this.startTime;
        c.endTime = this.endTime;
        c.recurrence = this.recurrence;
        c.recurrenceUntil = this.recurrenceUntil;
        c.location = this.location;
        c.videoLink = this.videoLink;
        c.guests = this.guests != null ? new ArrayList<>(this.guests) : new ArrayList<>();
        c.reminders = this.reminders != null ? new ArrayList<>(this.reminders) : new ArrayList<>();
        c.availability = this.availability;
        c.visibility = this.visibility;
        c.description = this.description;
        c.completed = this.completed;
        c.completedDates = this.completedDates != null ? new ArrayList<>(this.completedDates) : new ArrayList<>();
        c.excludedDates = this.excludedDates != null ? new ArrayList<>(this.excludedDates) : new ArrayList<>();
        c.version = this.version;
        return c;
    }

    /** Số lần đã lưu (bắt đầu từ 0); kho lưu từ chối bản có version khác bản đang lưu. */
    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind != null ? kind : "event";
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCalendarId() {
        return calendarId;
    }

    public void setCalendarId(String calendarId) {
        this.calendarId = calendarId;
    }

    public String getColorOverride() {
        return colorOverride;
    }

    public void setColorOverride(String colorOverride) {
        this.colorOverride = (colorOverride != null && !colorOverride.isBlank()) ? colorOverride : null;
    }

    public boolean isAllDay() {
        return allDay;
    }

    public void setAllDay(boolean allDay) {
        this.allDay = allDay;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public String getStartTime() {
        return startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public String getRecurrence() {
        return recurrence;
    }

    public void setRecurrence(String recurrence) {
        this.recurrence = (recurrence != null && !recurrence.isBlank()) ? recurrence : "none";
    }

    public String getRecurrenceUntil() {
        return recurrenceUntil;
    }

    public void setRecurrenceUntil(String recurrenceUntil) {
        this.recurrenceUntil = (recurrenceUntil != null && !recurrenceUntil.isBlank()) ? recurrenceUntil : null;
    }

    public String getLocation() {
        return location != null ? location : "";
    }

    public void setLocation(String location) {
        this.location = location != null ? location : "";
    }

    public String getVideoLink() {
        return videoLink != null ? videoLink : "";
    }

    public void setVideoLink(String videoLink) {
        this.videoLink = videoLink != null ? videoLink : "";
    }

    public List<String> getGuests() {
        if (guests == null) {
            guests = new ArrayList<>();
        }
        return guests;
    }

    public void setGuests(List<String> guests) {
        this.guests = guests != null ? new ArrayList<>(guests) : new ArrayList<>();
    }

    public List<Integer> getReminders() {
        if (reminders == null) {
            reminders = new ArrayList<>();
        }
        return reminders;
    }

    public void setReminders(List<Integer> reminders) {
        this.reminders = reminders != null ? new ArrayList<>(reminders) : new ArrayList<>();
    }

    public String getAvailability() {
        return availability != null ? availability : "busy";
    }

    public void setAvailability(String availability) {
        this.availability = availability != null ? availability : "busy";
    }

    public String getVisibility() {
        return visibility != null ? visibility : "default";
    }

    public void setVisibility(String visibility) {
        this.visibility = visibility != null ? visibility : "default";
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public void setDescription(String description) {
        this.description = description != null ? description : "";
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public List<String> getCompletedDates() {
        if (completedDates == null) {
            completedDates = new ArrayList<>();
        }
        return completedDates;
    }

    public void setCompletedDates(List<String> completedDates) {
        this.completedDates = completedDates != null ? new ArrayList<>(completedDates) : new ArrayList<>();
    }

    public List<String> getExcludedDates() {
        if (excludedDates == null) {
            excludedDates = new ArrayList<>();
        }
        return excludedDates;
    }

    public void setExcludedDates(List<String> excludedDates) {
        this.excludedDates = excludedDates != null ? new ArrayList<>(excludedDates) : new ArrayList<>();
    }

    // ----- Đọc theo kiểu (ARCH-08). Không phải getter JavaBean nên không ra JSON; dữ liệu lưu vẫn là chuỗi. -----

    public LocalDate startDay() {
        return LocalDate.parse(startDate.trim());
    }

    /** Ngày kết thúc (gồm cả ngày đó); trống thì bằng ngày bắt đầu. */
    public LocalDate endDay() {
        return (endDate == null || endDate.isBlank()) ? startDay() : LocalDate.parse(endDate.trim());
    }

    /** Quy tắc lặp; mã không biết coi như không lặp (validator đã chặn khi lưu). */
    public Recurrence recurrenceRule() {
        return Recurrence.parse(recurrence).orElse(Recurrence.NONE);
    }

    public Optional<LocalDate> recurrenceUntilDay() {
        return (recurrenceUntil == null || recurrenceUntil.isBlank())
                ? Optional.empty()
                : Optional.of(LocalDate.parse(recurrenceUntil.trim()));
    }

    /** Khung giờ bận trong ngày (xem {@link TimeRange#busy}). */
    public TimeRange busyTime() {
        return TimeRange.busy(startTime, endTime);
    }
}
