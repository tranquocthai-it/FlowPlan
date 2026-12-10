package com.flowplan.assistant.application;

import com.flowplan.assistant.domain.FreeSlot;
import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.assistant.domain.WeeklyTimeDna;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.UserCalendar;
import java.util.List;

/**
 * Cửa vào của trợ lý lịch cho tầng web. Mỗi việc nằm ở một lớp riêng (ARCH-07):
 *
 * <ul>
 *   <li>{@link VietnameseScheduleParser}: phân tích câu Gõ nhanh tiếng Việt (TC-SCHEDULE-03, TC-SCHEDULE-04)
 *   <li>{@link TimeDnaAnalyzer}: Time DNA tuần và radar xung đột (TC-STUDIO-06, TC-STUDIO-07)
 *   <li>{@link FreeSlotFinder}: gợi ý khe rảnh, khung gỡ xung đột 1 chạm (TC-STUDIO-07, TC-STUDIO-08)
 * </ul>
 */
public class SmartSchedulerService {

    private final VietnameseScheduleParser parser;
    private final TimeDnaAnalyzer timeDna;
    private final FreeSlotFinder slotFinder;

    public SmartSchedulerService(VietnameseScheduleParser parser, TimeDnaAnalyzer timeDna, FreeSlotFinder slotFinder) {
        this.parser = parser;
        this.timeDna = timeDna;
        this.slotFinder = slotFinder;
    }

    /** Dựng đủ ba phần từ một {@link CalendarEngineService}. */
    public SmartSchedulerService(CalendarEngineService engine) {
        this(new VietnameseScheduleParser(engine), engine, new FreeSlotFinder(engine));
    }

    private SmartSchedulerService(
            VietnameseScheduleParser parser, CalendarEngineService engine, FreeSlotFinder finder) {
        this(parser, new TimeDnaAnalyzer(engine, finder), finder);
    }

    public ParsedSchedule parseVietnameseScheduleText(String rawInput, String baseDateStr) {
        return parser.parse(rawInput, baseDateStr);
    }

    public ParsedSchedule parseVietnameseScheduleText(String rawInput, String baseDateStr, String defaultDateStr) {
        return parser.parse(rawInput, baseDateStr, defaultDateStr);
    }

    /** Xem {@link VietnameseScheduleParser#parse(String, String, String, List, List)}. */
    public ParsedSchedule parseVietnameseScheduleText(
            String rawInput,
            String baseDateStr,
            String defaultDateStr,
            List<CalendarItem> existingItems,
            List<UserCalendar> calendars) {
        return parser.parse(rawInput, baseDateStr, defaultDateStr, existingItems, calendars);
    }

    public WeeklyTimeDna analyzeWeeklyTimeDna(
            List<CalendarItem> items, List<UserCalendar> calendars, String selectedDate) {
        return timeDna.analyze(items, calendars, selectedDate);
    }

    public List<FreeSlot> findBestFreeSlots(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String selectedDate,
            int durationMins,
            String preferredPeriod) {
        return slotFinder.findBestFreeSlots(items, calendars, selectedDate, durationMins, preferredPeriod);
    }

    public String[] findNextNonConflictingSlot(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String dateStr,
            String targetItemId,
            int durationMins,
            int preferredStartMins) {
        return slotFinder.findNextNonConflictingSlot(
                items, calendars, dateStr, targetItemId, durationMins, preferredStartMins);
    }
}
