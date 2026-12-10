package com.flowplan.config;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotSame;
import static org.testng.Assert.assertTrue;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.UserCalendar;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.testng.annotations.Test;

/** ARCH-02: mọi phụ thuộc được dựng trong composition root, không còn singleton hay trạng thái tĩnh. */
public class CompositionRootTest {

    /** 02:00 sáng 15/03/2030 giờ Việt Nam = 19:00 ngày 14/03 giờ UTC. */
    private static final Clock FIXED = Clock.fixed(Instant.parse("2030-03-14T19:00:00Z"), ZoneOffset.UTC);

    @Test(description = "ARCH-02: hai context trong bộ nhớ không chia sẻ dữ liệu")
    public void inMemoryContextsAreIndependent() {
        try (AppContext a = AppContext.inMemory(FIXED);
                AppContext b = AppContext.inMemory(FIXED)) {
            assertNotSame(a.getScheduleService(), b.getScheduleService());

            UserCalendar created = a.getScheduleService().createCalendar("Chỉ có ở A", "#123456");

            assertTrue(ids(a.getScheduleService().listCalendars()).contains(created.getId()));
            assertFalse(ids(b.getScheduleService().listCalendars()).contains(created.getId()));
        }
    }

    @Test(description = "ARCH-02: không gian làm việc của người dùng mới dùng đồng hồ được truyền vào")
    public void newUserWorkspaceUsesInjectedClock() {
        try (AppContext ctx = AppContext.inMemory(FIXED)) {
            List<CalendarItem> items = ctx.getWorkspaces().forUser("alice").listItems(null);

            CalendarItem welcome = items.stream()
                    .filter(it -> "evt-welcome".equals(it.getId()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(welcome.getStartDate(), "2030-03-15");
        }
    }

    @Test(description = "ARCH-02: ngày hôm nay của context lấy từ múi giờ trong cấu hình")
    public void todayFollowsConfiguredZone() {
        try (AppContext ctx = AppContext.inMemory(FIXED)) {
            assertEquals(ctx.getUserTime().today().toString(), "2030-03-15");
        }
    }

    private static List<String> ids(List<UserCalendar> calendars) {
        return calendars.stream().map(UserCalendar::getId).toList();
    }
}
