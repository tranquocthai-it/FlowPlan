package com.flowplan.shared.time;

import static org.testng.Assert.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.testng.annotations.Test;

/** Unit test BUG-05: "hôm nay" phía server tính theo múi giờ người dùng, không theo múi giờ máy chủ. */
public class UserTimeTest {

    /** 01:30 sáng 09/12 giờ Việt Nam = 18:30 ngày 08/12 giờ UTC (múi giờ container thường gặp trên hosting). */
    private static final Clock UTC_SERVER_CLOCK = Clock.fixed(Instant.parse("2026-12-08T18:30:00Z"), ZoneOffset.UTC);

    @Test(description = "BUG-05: 1h30 sáng giờ Việt Nam vẫn là ngày 09/12 dù máy chủ chạy UTC")
    public void todayUsesUserZoneNotServerZone() {
        UserTime time = new UserTime(UserTime.DEFAULT_ZONE, UTC_SERVER_CLOCK);
        assertEquals(time.today(), LocalDate.of(2026, 12, 9));
    }
}
