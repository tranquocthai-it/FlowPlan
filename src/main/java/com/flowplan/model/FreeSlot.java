package com.flowplan.model;

/**
 * Gợi ý một khe thời gian rảnh tự động theo thời lượng và buổi ưu tiên.
 */
public class FreeSlot {

    private String dateStr;
    private String weekdayLabel;
    private String startTime;
    private String endTime;
    private int freeMinutes;
    private String period; // "morning" | "afternoon" | "evening"

    public FreeSlot() {
    }

    public FreeSlot(
            String dateStr,
            String weekdayLabel,
            String startTime,
            String endTime,
            int freeMinutes,
            String period
    ) {
        this.dateStr = dateStr;
        this.weekdayLabel = weekdayLabel;
        this.startTime = startTime;
        this.endTime = endTime;
        this.freeMinutes = freeMinutes;
        this.period = period;
    }

    public String getDateStr() {
        return dateStr;
    }

    public void setDateStr(String dateStr) {
        this.dateStr = dateStr;
    }

    public String getWeekdayLabel() {
        return weekdayLabel;
    }

    public void setWeekdayLabel(String weekdayLabel) {
        this.weekdayLabel = weekdayLabel;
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

    public int getFreeMinutes() {
        return freeMinutes;
    }

    public void setFreeMinutes(int freeMinutes) {
        this.freeMinutes = freeMinutes;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }
}
