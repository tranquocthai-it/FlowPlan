package com.flowplan.schedule.domain;

import java.time.LocalTime;

/**
 * Khung giờ trong một ngày, {@code start} tới {@code end} (không gồm {@code end}) (ARCH-08). Thay cho việc tính phút từ
 * chuỗi "HH:mm" lặp lại ở bộ bung lịch, Time DNA và tìm khe rảnh.
 */
public record TimeRange(LocalTime start, LocalTime end) {

    private static final LocalTime DEFAULT_START = LocalTime.of(9, 0);
    private static final int MIN_BUSY_MINUTES = 15;
    private static final int DEFAULT_MINUTES = 60;
    private static final int LAST_MINUTE = 23 * 60 + 59;

    public TimeRange {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Khung giờ cần đủ giờ bắt đầu và kết thúc.");
        }
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("Giờ kết thúc không được trước giờ bắt đầu.");
        }
    }

    /**
     * Khung giờ bận của một mục lịch, đọc khoan dung như trước ARCH-08: giờ bắt đầu sai / thiếu là 09:00, giờ kết thúc
     * sai / thiếu là bắt đầu + 60 phút, ngắn nhất 15 phút, không vượt 23:59.
     */
    public static TimeRange busy(String startTime, String endTime) {
        int start = minutesOrDefault(startTime, DEFAULT_START.toSecondOfDay() / 60);
        int end = Math.max(start + MIN_BUSY_MINUTES, minutesOrDefault(endTime, start + DEFAULT_MINUTES));
        return ofMinutes(start, end);
    }

    public static TimeRange ofMinutes(int startMinutes, int endMinutes) {
        return new TimeRange(toTime(startMinutes), toTime(Math.max(startMinutes, endMinutes)));
    }

    public int startMinutes() {
        return start.toSecondOfDay() / 60;
    }

    public int endMinutes() {
        return end.toSecondOfDay() / 60;
    }

    public int minutes() {
        return endMinutes() - startMinutes();
    }

    /** Hai khung chồng lên nhau; chạm mép (10:00 kết thúc, 10:00 bắt đầu) không tính. */
    public boolean overlaps(TimeRange other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    /** "HH:mm" cho số phút trong ngày, kẹp trong 00:00–23:59. */
    public static String format(int minutes) {
        LocalTime time = toTime(minutes);
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }

    private static LocalTime toTime(int minutes) {
        return LocalTime.ofSecondOfDay(Math.max(0, Math.min(LAST_MINUTE, minutes)) * 60L);
    }

    private static int minutesOrDefault(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String[] parts = value.trim().split(":");
        if (parts.length != 2) {
            return fallback;
        }
        try {
            return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
