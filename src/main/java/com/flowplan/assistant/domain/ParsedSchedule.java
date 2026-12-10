package com.flowplan.assistant.domain;

import com.flowplan.schedule.domain.CalendarItem;
import java.util.ArrayList;
import java.util.List;

/**
 * Kết quả bóc tách câu lệnh lịch trình tiếng Việt tự nhiên (Gõ nhanh).
 */
public class ParsedSchedule {

    private String title;
    private String startDate;
    private String endDate;
    private String startTime;
    private String endTime;
    private boolean allDay;
    private String recurrence;
    private String location;
    private String kind;
    private List<String> confidenceNotes = new ArrayList<>();
    private CalendarItem conflictItem;
    private String suggestedCalendarId;

    public ParsedSchedule() {}

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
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

    public boolean isAllDay() {
        return allDay;
    }

    public void setAllDay(boolean allDay) {
        this.allDay = allDay;
    }

    public String getRecurrence() {
        return recurrence;
    }

    public void setRecurrence(String recurrence) {
        this.recurrence = recurrence;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public List<String> getConfidenceNotes() {
        return confidenceNotes;
    }

    public void setConfidenceNotes(List<String> confidenceNotes) {
        this.confidenceNotes = confidenceNotes != null ? confidenceNotes : new ArrayList<>();
    }

    public CalendarItem getConflictItem() {
        return conflictItem;
    }

    public void setConflictItem(CalendarItem conflictItem) {
        this.conflictItem = conflictItem;
    }

    /** Bộ lịch gợi ý theo nội dung câu (BUG-02); người dùng vẫn đổi được trong modal. */
    public String getSuggestedCalendarId() {
        return suggestedCalendarId;
    }

    public void setSuggestedCalendarId(String suggestedCalendarId) {
        this.suggestedCalendarId = suggestedCalendarId;
    }
}
