package com.flowplan.assistant.application;

import static com.flowplan.assistant.application.AssistantFixtures.CALENDARS;
import static com.flowplan.assistant.application.AssistantFixtures.MONDAY;
import static com.flowplan.assistant.application.AssistantFixtures.event;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

import com.flowplan.assistant.domain.FreeSlot;
import com.flowplan.schedule.application.CalendarEngineService;
import java.util.List;
import org.testng.annotations.Test;

/** ARCH-07: tìm khe rảnh tách khỏi SmartSchedulerService. */
public class FreeSlotFinderTest {

    private final FreeSlotFinder finder = new FreeSlotFinder(new CalendarEngineService());

    @Test(description = "ARCH-07: khe rảnh buổi sáng bỏ qua giờ bận và khe ngắn hơn thời lượng cần")
    public void morningSlotsSkipBusyTime() {
        List<FreeSlot> slots = finder.findBestFreeSlots(
                List.of(event("hop", MONDAY, "08:00", "10:00")), CALENDARS, MONDAY, 60, "morning");

        FreeSlot first = slots.get(0);
        assertEquals(first.getDateStr(), MONDAY);
        assertEquals(first.getStartTime(), "10:00");
        assertEquals(first.getEndTime(), "11:00");
        assertEquals(first.getFreeMinutes(), 120);
        assertEquals(first.getPeriod(), "morning");
    }

    @Test(description = "ARCH-07: gỡ xung đột chọn khung gần nhất không đụng việc khác, bỏ qua chính việc cần dời")
    public void nextSlotAvoidsOtherItems() {
        String[] slot = finder.findNextNonConflictingSlot(
                List.of(
                        event("a", MONDAY, "09:00", "10:00"),
                        event("b", MONDAY, "09:30", "10:30"),
                        event("c", MONDAY, "10:00", "11:00")),
                CALENDARS,
                MONDAY,
                "b",
                60,
                10 * 60);

        assertEquals(slot, new String[] {"11:00", "12:00"});
    }

    @Test(description = "ARCH-07: ngày kín lịch thì không có khung để dời")
    public void fullDayHasNoSlot() {
        assertNull(finder.findNextNonConflictingSlot(
                List.of(event("ca-ngay", MONDAY, "07:00", "22:00"), event("b", MONDAY, "09:00", "10:00")),
                CALENDARS,
                MONDAY,
                "b",
                60,
                9 * 60));
    }
}
