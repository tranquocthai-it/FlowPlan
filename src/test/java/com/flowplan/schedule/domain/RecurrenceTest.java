package com.flowplan.schedule.domain;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Optional;
import org.testng.annotations.Test;

/** ARCH-08: quy tắc lặp là value object thay cho chuỗi "daily" / "weekly"... */
public class RecurrenceTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    @Test(description = "ARCH-08: đọc mã lặp; trống là không lặp; mã lạ trả rỗng để validator báo lỗi")
    public void parseCodes() {
        assertEquals(Recurrence.parse("weekly"), Optional.of(Recurrence.WEEKLY));
        assertEquals(Recurrence.parse(null), Optional.of(Recurrence.NONE));
        assertEquals(Recurrence.parse(" "), Optional.of(Recurrence.NONE));
        assertEquals(Recurrence.parse("hourly"), Optional.empty());
        assertEquals(Recurrence.MONTHLY.code(), "monthly");
    }

    @Test(description = "ARCH-08: ngày nào khớp quy tắc lặp tính từ ngày bắt đầu")
    public void matches() {
        assertTrue(Recurrence.WEEKLY.matches(MONDAY, MONDAY.plusWeeks(3)));
        assertFalse(Recurrence.WEEKLY.matches(MONDAY, MONDAY.plusDays(1)));
        assertFalse(Recurrence.WEEKDAYS.matches(MONDAY, LocalDate.of(2026, 12, 12)));
        assertFalse(Recurrence.MONTHLY.matches(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)));
        assertTrue(Recurrence.YEARLY.matches(LocalDate.of(2024, 2, 10), LocalDate.of(2026, 2, 10)));
        assertFalse(Recurrence.NONE.matches(MONDAY, MONDAY.plusDays(1)));
    }
}
