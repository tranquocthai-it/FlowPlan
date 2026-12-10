package com.flowplan.assistant.domain;

import com.flowplan.schedule.domain.CalendarItem;

/**
 * Cặp sự kiện bị trùng khung giờ trong cùng một ngày kèm gợi ý khe giờ dời tự động.
 */
public class TimeConflict {

    private String dateStr;
    private CalendarItem itemA;
    private CalendarItem itemB;
    private String overlapStart;
    private String overlapEnd;
    private String suggestedStartTime;
    private String suggestedEndTime;

    public TimeConflict() {}

    public TimeConflict(
            String dateStr,
            CalendarItem itemA,
            CalendarItem itemB,
            String overlapStart,
            String overlapEnd,
            String suggestedStartTime,
            String suggestedEndTime) {
        this.dateStr = dateStr;
        this.itemA = itemA;
        this.itemB = itemB;
        this.overlapStart = overlapStart;
        this.overlapEnd = overlapEnd;
        this.suggestedStartTime = suggestedStartTime;
        this.suggestedEndTime = suggestedEndTime;
    }

    public String getDateStr() {
        return dateStr;
    }

    public void setDateStr(String dateStr) {
        this.dateStr = dateStr;
    }

    public CalendarItem getItemA() {
        return itemA;
    }

    public void setItemA(CalendarItem itemA) {
        this.itemA = itemA;
    }

    public CalendarItem getItemB() {
        return itemB;
    }

    public void setItemB(CalendarItem itemB) {
        this.itemB = itemB;
    }

    public String getOverlapStart() {
        return overlapStart;
    }

    public void setOverlapStart(String overlapStart) {
        this.overlapStart = overlapStart;
    }

    public String getOverlapEnd() {
        return overlapEnd;
    }

    public void setOverlapEnd(String overlapEnd) {
        this.overlapEnd = overlapEnd;
    }

    public String getSuggestedStartTime() {
        return suggestedStartTime;
    }

    public void setSuggestedStartTime(String suggestedStartTime) {
        this.suggestedStartTime = suggestedStartTime;
    }

    public String getSuggestedEndTime() {
        return suggestedEndTime;
    }

    public void setSuggestedEndTime(String suggestedEndTime) {
        this.suggestedEndTime = suggestedEndTime;
    }
}
