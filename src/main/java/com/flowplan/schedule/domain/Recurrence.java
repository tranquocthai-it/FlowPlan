package com.flowplan.schedule.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;

/** Quy tắc lặp của một mục lịch (ARCH-08). Mã chuỗi ({@link #code()}) là thứ được lưu và đi qua API. */
public enum Recurrence {
    NONE("none"),
    DAILY("daily"),
    WEEKLY("weekly"),
    WEEKDAYS("weekdays"),
    MONTHLY("monthly"),
    YEARLY("yearly");

    private final String code;

    Recurrence(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    /** Mã trống là {@link #NONE}; mã không biết (kể cả khác hoa thường) trả rỗng để validator báo lỗi. */
    public static Optional<Recurrence> parse(String code) {
        if (code == null || code.isBlank()) {
            return Optional.of(NONE);
        }
        for (Recurrence r : values()) {
            if (r.code.equals(code)) {
                return Optional.of(r);
            }
        }
        return Optional.empty();
    }

    /** {@code day} có phải một lần lặp của chuỗi bắt đầu từ {@code start} không (chưa xét hạn kết thúc). */
    public boolean matches(LocalDate start, LocalDate day) {
        return switch (this) {
            case NONE -> day.equals(start);
            case DAILY -> true;
            case WEEKLY -> day.getDayOfWeek() == start.getDayOfWeek();
            case WEEKDAYS -> day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
            case MONTHLY -> day.getDayOfMonth() == start.getDayOfMonth();
            case YEARLY -> day.getMonth() == start.getMonth() && day.getDayOfMonth() == start.getDayOfMonth();
        };
    }
}
