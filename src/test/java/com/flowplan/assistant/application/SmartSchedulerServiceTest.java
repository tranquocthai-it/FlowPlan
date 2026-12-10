package com.flowplan.assistant.application;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.infrastructure.JsonFileScheduleRepository;
import java.text.Normalizer;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/**
 * Unit test cho bộ phân tích Gõ nhanh tiếng Việt (TEST-01, BUG-01).
 *
 * <p>Tách riêng khỏi bộ test môn Kiểm thử nâng cao (GridTest, ScheduleTest, StudioTest). Mốc cố định: hôm nay là Thứ
 * Hai 07/12/2026.
 */
public class SmartSchedulerServiceTest {

    private static final String TODAY = "2026-12-07"; // Thứ Hai
    private static final String VIEWED_NEXT_WEEK = "2026-12-16"; // Thứ Tư tuần sau, đang xem trên lịch

    private final SmartSchedulerService parser = new SmartSchedulerService(new CalendarEngineService());

    private ParsedSchedule parse(String text) {
        return parser.parseVietnameseScheduleText(text, TODAY);
    }

    // ---- BUG-01: mốc ngày tương đối luôn là hôm nay, không phải ngày đang xem ----

    @Test(description = "BUG-01: 'thứ 4' tính từ hôm nay dù người dùng đang xem tuần khác")
    public void weekdayIsRelativeToTodayNotViewedDate() {
        ParsedSchedule p = parser.parseVietnameseScheduleText("Họp 1:1 thứ 4 10h", TODAY, VIEWED_NEXT_WEEK);
        assertEquals(p.getStartDate(), "2026-12-09");
        assertEquals(p.getStartTime(), "10:00");
    }

    @Test(description = "BUG-01: 'ngày mai' tính từ hôm nay dù đang xem tuần khác")
    public void tomorrowIsRelativeToToday() {
        ParsedSchedule p = parser.parseVietnameseScheduleText("Gọi khách ngày mai 9h", TODAY, VIEWED_NEXT_WEEK);
        assertEquals(p.getStartDate(), "2026-12-08");
    }

    @Test(description = "BUG-01: câu không có ngày thì dùng ngày đang xem")
    public void sentenceWithoutDateUsesViewedDate() {
        ParsedSchedule p = parser.parseVietnameseScheduleText("Viết báo cáo 14h", TODAY, VIEWED_NEXT_WEEK);
        assertEquals(p.getStartDate(), VIEWED_NEXT_WEEK);
        assertEquals(p.getEndDate(), VIEWED_NEXT_WEEK);
    }

    @Test(description = "BUG-01: 'hôm nay' luôn là hôm nay, kể cả khi đang xem ngày khác")
    public void todayKeywordIgnoresViewedDate() {
        ParsedSchedule p = parser.parseVietnameseScheduleText("Chạy bộ hôm nay 18h", TODAY, VIEWED_NEXT_WEEK);
        assertEquals(p.getStartDate(), TODAY);
    }

    // ---- TEST-01: ngày ----

    @DataProvider
    public Object[][] relativeDates() {
        return new Object[][] {
            {"Họp thứ 2 9h", "2026-12-07"},
            {"Họp thứ 3 9h", "2026-12-08"},
            {"Họp thứ 7 9h", "2026-12-12"},
            {"Họp T5 9h", "2026-12-10"},
            {"Đi chợ chủ nhật 9h", "2026-12-13"},
            {"Họp ngày mai 9h", "2026-12-08"},
            {"Họp mai 9h", "2026-12-08"},
            {"Họp ngày kia 9h", "2026-12-09"},
            {"Họp mốt 9h", "2026-12-09"},
            {"Họp hôm nay 9h", "2026-12-07"},
            {"Họp ngày 24/12 9h", "2026-12-24"},
        };
    }

    @Test(dataProvider = "relativeDates", description = "TEST-01: thứ, ngày mai, ngày kia, hôm nay, dd/mm")
    public void parsesDates(String text, String expectedDate) {
        assertEquals(parse(text).getStartDate(), expectedDate, text);
    }

    @Test(description = "TEST-01: khoảng ngày dd/mm - dd/mm")
    public void parsesDateRange() {
        ParsedSchedule p = parse("Du lịch 24/12 - 27/12");
        assertEquals(p.getStartDate(), "2026-12-24");
        assertEquals(p.getEndDate(), "2026-12-27");
    }

    // ---- TEST-01: giờ ----

    @DataProvider
    public Object[][] times() {
        return new Object[][] {
            {"Họp 14h-15h30", "14:00", "15:30"},
            {"Họp từ 9h đến 11h", "09:00", "11:00"},
            {"Họp 14 giờ 30 phút", "14:30", "15:30"},
            {"Họp lúc 8:15", "08:15", "09:15"},
            {"Họp 10h trong 45 phút", "10:00", "10:45"},
            {"Họp 10h trong 2 tiếng", "10:00", "12:00"},
            {"Hội thảo cả ngày", "08:00", "18:00"},
        };
    }

    @Test(dataProvider = "times", description = "TEST-01: khoảng giờ, giờ đơn, thời lượng, cả ngày")
    public void parsesTimes(String text, String start, String end) {
        ParsedSchedule p = parse(text);
        assertEquals(p.getStartTime(), start, text);
        assertEquals(p.getEndTime(), end, text);
    }

    // ---- TEST-01: lặp lại, địa điểm, loại ----

    @DataProvider
    public Object[][] recurrences() {
        return new Object[][] {
            {"Tập gym mỗi ngày 6h", "daily"},
            {"Stand-up T2-T6 9h", "weekdays"},
            {"Họp nhóm hàng tuần thứ 6 16h", "weekly"},
            {"Trả tiền nhà hằng tháng 5/12", "monthly"},
            {"Sinh nhật mẹ hằng năm 20/12", "yearly"},
            {"Họp 9h", "none"},
        };
    }

    @Test(dataProvider = "recurrences", description = "TEST-01: quy tắc lặp")
    public void parsesRecurrence(String text, String expected) {
        assertEquals(parse(text).getRecurrence(), expected, text);
    }

    @Test(description = "TEST-01: địa điểm sau 'tại' được tách khỏi tiêu đề")
    public void extractsLocation() {
        ParsedSchedule p = parse("Cà phê với An tại Highlands Lê Lợi thứ 5 15h");
        assertEquals(p.getLocation(), "Highlands Lê Lợi");
        assertEquals(p.getStartDate(), "2026-12-10");
        assertTrue(!p.getTitle().contains("Highlands"), p.getTitle());
    }

    @Test(description = "TEST-01: nhận diện việc cần làm (task)")
    public void detectsTask() {
        assertEquals(parse("Nộp báo cáo thứ 6 17h").getKind(), "task");
        assertEquals(parse("Họp khách hàng thứ 6 17h").getKind(), "event");
    }

    @Test(description = "TEST-01: chữ có dấu dạng NFD cho kết quả giống NFC")
    public void handlesDecomposedUnicode() {
        String nfd = Normalizer.normalize("Họp ngày mai 9h", Normalizer.Form.NFD);
        assertEquals(parse(nfd).getStartDate(), "2026-12-08");
    }

    // ---- BUG-02: gợi ý bộ lịch theo từ khóa ----

    @DataProvider
    public Object[][] calendarSuggestions() {
        return new Object[][] {
            {"Họp review sprint thứ 3 10h", "cal-work"},
            {"Gặp khách hàng ngày mai 14h", "cal-work"},
            {"Ôn tập SOF3033 ngày mai 13h", "cal-study"},
            {"Làm đồ án tốt nghiệp thứ 7 9h", "cal-study"},
            {"Sinh nhật mẹ 20/12", "cal-holidays"},
            {"Nộp báo cáo thứ 6 17h", "cal-tasks"},
            {"Đi chợ chủ nhật 9h", "cal-personal"},
        };
    }

    @Test(
            dataProvider = "calendarSuggestions",
            description = "BUG-02: gợi ý bộ lịch phù hợp thay vì luôn là Lịch cá nhân")
    public void suggestsCalendarByKeyword(String text, String expectedCalendarId) {
        ParsedSchedule p = parser.parseVietnameseScheduleText(
                text, TODAY, TODAY, java.util.List.of(), JsonFileScheduleRepository.createDefaultCalendars());
        assertEquals(p.getSuggestedCalendarId(), expectedCalendarId, text);
    }

    @Test(description = "BUG-02: không gợi ý bộ lịch mà người dùng không có")
    public void doesNotSuggestMissingCalendar() {
        java.util.List<com.flowplan.schedule.domain.UserCalendar> onlyPersonal =
                JsonFileScheduleRepository.createDefaultCalendars().stream()
                        .filter(c -> c.getId().equals("cal-personal"))
                        .toList();
        ParsedSchedule p = parser.parseVietnameseScheduleText(
                "Họp review thứ 3 10h", TODAY, TODAY, java.util.List.of(), onlyPersonal);
        assertEquals(p.getSuggestedCalendarId(), "cal-personal");
    }
}
