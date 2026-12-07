package com.flowplan.model;

/**
 * Một lần xuất hiện cụ thể sau khi bung quy tắc lặp lại (recurrence) và sự kiện nhiều ngày.
 */
public class ExpandedOccurrence {

    private String occurrenceKey;
    private CalendarItem item;
    private String occurrenceStartDate;
    private String occurrenceEndDate;
    private String color;
    private boolean completed;

    public ExpandedOccurrence() {
    }

    public ExpandedOccurrence(
            String occurrenceKey,
            CalendarItem item,
            String occurrenceStartDate,
            String occurrenceEndDate,
            String color,
            boolean completed
    ) {
        this.occurrenceKey = occurrenceKey;
        this.item = item;
        this.occurrenceStartDate = occurrenceStartDate;
        this.occurrenceEndDate = occurrenceEndDate;
        this.color = color;
        this.completed = completed;
    }

    public String getOccurrenceKey() {
        return occurrenceKey;
    }

    public void setOccurrenceKey(String occurrenceKey) {
        this.occurrenceKey = occurrenceKey;
    }

    public CalendarItem getItem() {
        return item;
    }

    public void setItem(CalendarItem item) {
        this.item = item;
    }

    public String getOccurrenceStartDate() {
        return occurrenceStartDate;
    }

    public void setOccurrenceStartDate(String occurrenceStartDate) {
        this.occurrenceStartDate = occurrenceStartDate;
    }

    public String getOccurrenceEndDate() {
        return occurrenceEndDate;
    }

    public void setOccurrenceEndDate(String occurrenceEndDate) {
        this.occurrenceEndDate = occurrenceEndDate;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }
}
