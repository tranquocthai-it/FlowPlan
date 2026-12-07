package com.flowplan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Báo cáo phân tích Time DNA tuần: tổng giờ, tỷ lệ theo bộ lịch, ngày bận nhất, ngày quá tải và xung đột.
 */
public class WeeklyTimeDna {

    public static class CalendarBreakdown {
        private String calendarId;
        private String name;
        private String color;
        private int minutes;
        private int percent;
        private int count;

        public CalendarBreakdown() {
        }

        public CalendarBreakdown(String calendarId, String name, String color, int minutes, int percent, int count) {
            this.calendarId = calendarId;
            this.name = name;
            this.color = color;
            this.minutes = minutes;
            this.percent = percent;
            this.count = count;
        }

        public String getCalendarId() {
            return calendarId;
        }

        public void setCalendarId(String calendarId) {
            this.calendarId = calendarId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getColor() {
            return color;
        }

        public void setColor(String color) {
            this.color = color;
        }

        public int getMinutes() {
            return minutes;
        }

        public void setMinutes(int minutes) {
            this.minutes = minutes;
        }

        public int getPercent() {
            return percent;
        }

        public void setPercent(int percent) {
            this.percent = percent;
        }

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            this.count = count;
        }
    }

    public static class DaySummary {
        private String dateStr;
        private String label;
        private int minutes;

        public DaySummary() {
        }

        public DaySummary(String dateStr, String label, int minutes) {
            this.dateStr = dateStr;
            this.label = label;
            this.minutes = minutes;
        }

        public String getDateStr() {
            return dateStr;
        }

        public void setDateStr(String dateStr) {
            this.dateStr = dateStr;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }

        public int getMinutes() {
            return minutes;
        }

        public void setMinutes(int minutes) {
            this.minutes = minutes;
        }
    }

    private String weekStart;
    private String weekEnd;
    private int totalMinutes;
    private List<CalendarBreakdown> byCalendar = new ArrayList<>();
    private DaySummary busiestDay;
    private List<DaySummary> overloadedDays = new ArrayList<>();
    private List<TimeConflict> conflicts = new ArrayList<>();

    public WeeklyTimeDna() {
    }

    public String getWeekStart() {
        return weekStart;
    }

    public void setWeekStart(String weekStart) {
        this.weekStart = weekStart;
    }

    public String getWeekEnd() {
        return weekEnd;
    }

    public void setWeekEnd(String weekEnd) {
        this.weekEnd = weekEnd;
    }

    public int getTotalMinutes() {
        return totalMinutes;
    }

    public void setTotalMinutes(int totalMinutes) {
        this.totalMinutes = totalMinutes;
    }

    public List<CalendarBreakdown> getByCalendar() {
        return byCalendar;
    }

    public void setByCalendar(List<CalendarBreakdown> byCalendar) {
        this.byCalendar = byCalendar != null ? byCalendar : new ArrayList<>();
    }

    public DaySummary getBusiestDay() {
        return busiestDay;
    }

    public void setBusiestDay(DaySummary busiestDay) {
        this.busiestDay = busiestDay;
    }

    public List<DaySummary> getOverloadedDays() {
        return overloadedDays;
    }

    public void setOverloadedDays(List<DaySummary> overloadedDays) {
        this.overloadedDays = overloadedDays != null ? overloadedDays : new ArrayList<>();
    }

    public List<TimeConflict> getConflicts() {
        return conflicts;
    }

    public void setConflicts(List<TimeConflict> conflicts) {
        this.conflicts = conflicts != null ? conflicts : new ArrayList<>();
    }
}
