package com.flowplan.assistant.application;

import static com.flowplan.assistant.application.AssistantFixtures.CALENDARS;
import static com.flowplan.assistant.application.AssistantFixtures.MONDAY;
import static com.flowplan.assistant.application.AssistantFixtures.event;
import static org.testng.Assert.assertEquals;

import com.flowplan.assistant.domain.TimeConflict;
import com.flowplan.assistant.domain.WeeklyTimeDna;
import com.flowplan.schedule.application.CalendarEngineService;
import java.util.List;
import org.testng.annotations.Test;

/** ARCH-07: thống kê Time DNA tuần tách khỏi SmartSchedulerService. */
public class TimeDnaAnalyzerTest {

    private final CalendarEngineService engine = new CalendarEngineService();
    private final TimeDnaAnalyzer analyzer = new TimeDnaAnalyzer(engine, new FreeSlotFinder(engine));

    @Test(description = "ARCH-07: hai việc trùng giờ thành một xung đột kèm khung gợi ý dời việc sau")
    public void overlappingItemsBecomeConflictWithSuggestion() {
        WeeklyTimeDna dna = analyzer.analyze(
                List.of(event("a", MONDAY, "09:00", "10:00"), event("b", MONDAY, "09:30", "10:30")),
                CALENDARS,
                "2026-12-10");

        assertEquals(dna.getWeekStart(), MONDAY);
        assertEquals(dna.getConflicts().size(), 1);
        TimeConflict conflict = dna.getConflicts().get(0);
        assertEquals(conflict.getOverlapStart(), "09:30");
        assertEquals(conflict.getOverlapEnd(), "10:00");
        assertEquals(conflict.getSuggestedStartTime(), "10:00");
        assertEquals(conflict.getSuggestedEndTime(), "11:00");
    }

    @Test(description = "ARCH-07: ngày từ 6 giờ trở lên bị đánh dấu quá tải và là ngày bận nhất")
    public void longDayIsOverloaded() {
        WeeklyTimeDna dna = analyzer.analyze(List.of(event("dai", MONDAY, "08:00", "15:00")), CALENDARS, MONDAY);

        assertEquals(dna.getTotalMinutes(), 420);
        assertEquals(dna.getBusiestDay().getDateStr(), MONDAY);
        assertEquals(dna.getOverloadedDays().size(), 1);
        assertEquals(dna.getByCalendar().get(0).getCalendarId(), "cal-work");
    }
}
