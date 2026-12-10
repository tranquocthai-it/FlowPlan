package com.flowplan.schedule.domain;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.testng.annotations.Test;

/** ARCH-08: CalendarItem có cách đọc theo kiểu, JSON lưu trữ và API giữ nguyên chuỗi. */
public class CalendarItemTypedTest {

    @Test(description = "ARCH-08: ngày kết thúc trống thì bằng ngày bắt đầu; mã lặp lạ coi như không lặp")
    public void typedAccessors() {
        CalendarItem item = new CalendarItem();
        item.setStartDate("2026-12-07");
        item.setEndDate("");
        item.setRecurrence("hourly");
        item.setStartTime("08:00");
        item.setEndTime("09:30");

        assertEquals(item.startDay(), LocalDate.of(2026, 12, 7));
        assertEquals(item.endDay(), LocalDate.of(2026, 12, 7));
        assertEquals(item.recurrenceRule(), Recurrence.NONE);
        assertFalse(item.recurrenceUntilDay().isPresent());
        assertEquals(item.busyTime().minutes(), 90);
    }

    @Test(description = "ARCH-08: JSON của CalendarItem không thêm trường mới (lưu trữ và API v1 không đổi)")
    public void jsonUnchanged() throws Exception {
        CalendarItem item = new CalendarItem();
        item.setStartDate("2026-12-07");
        item.setRecurrenceUntil("2026-12-31");
        String json = new ObjectMapper().writeValueAsString(item);

        assertTrue(json.contains("\"startDate\":\"2026-12-07\""), json);
        for (String typed : new String[] {"startDay", "endDay", "recurrenceRule", "recurrenceUntilDay", "busyTime"}) {
            assertFalse(json.contains(typed), typed + " không được ra JSON: " + json);
        }
    }
}
