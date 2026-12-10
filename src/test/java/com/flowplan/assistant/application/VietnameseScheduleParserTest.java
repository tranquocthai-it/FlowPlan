package com.flowplan.assistant.application;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.shared.error.ValidationException;
import org.testng.annotations.Test;

/** ARCH-07: bộ phân tích Gõ nhanh chịu được câu dài hoặc cố ý gây chậm (CodeQL polynomial ReDoS). */
public class VietnameseScheduleParserTest {

    private static final String TODAY = "2026-12-10";
    private final VietnameseScheduleParser parser = new VietnameseScheduleParser(new CalendarEngineService());

    @Test(description = "ARCH-07: câu quá giới hạn ký tự bị từ chối với lỗi trường text")
    public void rejectsOverlongInput() {
        String tooLong = "a".repeat(VietnameseScheduleParser.MAX_INPUT_CHARS + 1);
        ValidationException ex = expectThrows(ValidationException.class, () -> parser.parse(tooLong, TODAY));
        assertEquals(ex.getField(), "text");
    }

    @Test(description = "ARCH-07: chuỗi lặp dài tối đa (khoảng trắng, chữ số, 'sáng ') vẫn phân tích nhanh")
    public void adversarialInputStaysFast() {
        int max = VietnameseScheduleParser.MAX_INPUT_CHARS;
        String[] inputs = {
            "ở " + " ".repeat(max - 3) + "x",
            "9".repeat(max),
            "sáng ".repeat(max / 5),
            "chiều ".repeat(max / 6),
            "1 " + "\t".repeat(max - 3) + "-",
            "họp" + " -".repeat((max - 3) / 2),
        };
        for (String input : inputs) {
            long start = System.nanoTime();
            parser.parse(input, TODAY);
            long millis = (System.nanoTime() - start) / 1_000_000;
            assertTrue(
                    millis < 500, "phân tích mất " + millis + " ms cho chuỗi bắt đầu bằng '" + input.charAt(0) + "'");
        }
    }

    @Test(description = "ARCH-07: buổi sáng / chiều / tối và dấu thừa hai đầu tiêu đề vẫn xử lý như trước")
    public void periodWordsAndTitleEdges() {
        ParsedSchedule morning = parser.parse("- Họp nhóm sáng mai ,", TODAY);
        assertEquals(morning.getStartTime(), "08:30");
        assertEquals(morning.getTitle(), "Họp nhóm sáng");
        assertEquals(parser.parse("Chạy bộ chiều", TODAY).getStartTime(), "14:00");
        assertEquals(parser.parse("Xem phim tối", TODAY).getStartTime(), "19:30");
    }
}
