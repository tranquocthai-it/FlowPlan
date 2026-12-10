package com.flowplan.schedule.domain;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.LocalTime;
import org.testng.annotations.Test;

/** ARCH-08: khung giờ là value object thay cho cặp chuỗi "HH:mm" và phép tính phút lặp lại nhiều nơi. */
public class TimeRangeTest {

    @Test(description = "ARCH-08: đọc giờ chuẩn; thiếu giờ thì 09:00 và kéo dài 60 phút; ngắn hơn 15 phút thì nới ra")
    public void busyRangeFallbacks() {
        assertEquals(TimeRange.busy("08:15", "10:00"), new TimeRange(LocalTime.of(8, 15), LocalTime.of(10, 0)));
        assertEquals(TimeRange.busy(null, ""), new TimeRange(LocalTime.of(9, 0), LocalTime.of(10, 0)));
        assertEquals(TimeRange.busy("10:00", "10:05").endMinutes(), 10 * 60 + 15);
        assertEquals(TimeRange.busy("sai", "11:00").startMinutes(), 9 * 60);
    }

    @Test(description = "ARCH-08: hai khung chạm mép không tính là trùng")
    public void overlaps() {
        TimeRange morning = TimeRange.busy("09:00", "10:00");
        assertTrue(morning.overlaps(TimeRange.busy("09:30", "10:30")));
        assertFalse(morning.overlaps(TimeRange.busy("10:00", "11:00")));
        assertEquals(morning.minutes(), 60);
    }

    @Test(description = "ARCH-08: khung giờ chạm nửa đêm không tràn sang ngày sau")
    public void lateEveningStaysInDay() {
        TimeRange late = TimeRange.busy("23:50", null);
        assertEquals(late.endMinutes(), 23 * 60 + 59);
        assertEquals(TimeRange.format(23 * 60 + 59), "23:59");
    }
}
