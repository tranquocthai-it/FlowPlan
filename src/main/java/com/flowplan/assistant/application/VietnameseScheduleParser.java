package com.flowplan.assistant.application;

import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ExpandedOccurrence;
import com.flowplan.schedule.domain.UserCalendar;
import com.flowplan.shared.error.ValidationException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Phân tích câu Gõ nhanh tiếng Việt thành lịch hoặc việc cần làm (TC-SCHEDULE-03, TC-SCHEDULE-04; ARCH-07). */
public class VietnameseScheduleParser {

    /** Độ dài tối đa của một câu Gõ nhanh; giới hạn cả thời gian chạy regex trên dữ liệu người dùng. */
    public static final int MAX_INPUT_CHARS = 300;

    private static final Pattern TASK_HINT_PATTERN =
            Pattern.compile("(?iu)(?:^|\\s)(việc cần làm|task|nộp bài|nộp báo cáo|mua sắm|nhắc nhở)(?:\\s|$)");
    // Lượng từ có giới hạn trên ({0,10}, {1,4}, {1,120}) để regex chạy tuyến tính trên câu người dùng (CodeQL ReDoS).
    private static final Pattern LOCATION_PATTERN = Pattern.compile(
            "(?iu)(?:^|\\s)(?:tại|ở)\\s{1,10}([^,;]{1,120}?)(?=\\s{1,10}(?:lặp|mỗi|hàng|hằng|cả ngày|hôm nay|ngày mai|ngày kia|thứ\\s{1,10}[2-7]|chủ nhật|\\d{1,2}(?:[h:]|\\s{0,10}giờ)|\\d{1,2}/\\d{1,2})|$)");
    private static final Pattern DAILY_PATTERN = Pattern.compile("(?iu)(?:lặp\\s+)?(?:mỗi ngày|hằng ngày|hàng ngày)");
    private static final Pattern WEEKDAYS_PATTERN =
            Pattern.compile("(?iu)(?:lặp\\s+)?(?:t2\\s*[-–]\\s*t6|thứ\\s*2\\s*(?:đến|-|–)\\s*thứ\\s*6|ngày làm việc)");
    private static final Pattern WEEKLY_PATTERN = Pattern.compile("(?iu)(?:lặp\\s+)?(?:hàng tuần|hằng tuần|mỗi tuần)");
    private static final Pattern MONTHLY_PATTERN =
            Pattern.compile("(?iu)(?:lặp\\s+)?(?:hàng tháng|hằng tháng|mỗi tháng)");
    private static final Pattern YEARLY_PATTERN = Pattern.compile("(?iu)(?:lặp\\s+)?(?:hàng năm|hằng năm|mỗi năm)");
    private static final Pattern ALL_DAY_PATTERN = Pattern.compile("(?iu)(?:^|\\s)cả ngày(?:\\s|$)");

    private static final Pattern DATE_RANGE_PATTERN =
            Pattern.compile("(?iu)(?:từ\\s+)?(\\d{1,2})/(\\d{1,2})\\s*(?:đến|->|→|-|–)\\s*(\\d{1,2})/(\\d{1,2})");
    private static final Pattern SINGLE_DATE_PATTERN =
            Pattern.compile("(?iu)(?:ngày\\s+)?(\\d{1,2})/(\\d{1,2})(?!\\d)");
    private static final Pattern TOMORROW_PATTERN = Pattern.compile("(?iu)(?:^|\\s)(?:ngày mai|mai)(?=\\s|$)");
    private static final Pattern DAY_AFTER_PATTERN = Pattern.compile("(?iu)(?:^|\\s)(?:ngày kia|mốt)(?=\\s|$)");
    private static final Pattern TODAY_PATTERN = Pattern.compile("(?iu)(?:^|\\s)hôm nay(?=\\s|$)");
    private static final Pattern WEEKDAY_PATTERN =
            Pattern.compile("(?iu)(?:^|\\s)(?:thứ\\s*([2-7])|t([2-7])|chủ nhật|cn)(?=\\s|$)");

    private static final Pattern TIME_RANGE_PATTERN = Pattern.compile(
            "(?iu)(?:từ\\s{1,10})?(\\d{1,2})(?:(?:[h:]|\\s{0,10}giờ\\s{0,10})(\\d{1,2})?(?:\\s{0,10}(?:phút|p))?)?\\s{0,10}(?:-|–|đến|tới)\\s{0,10}(\\d{1,2})(?:(?:[h:]|\\s{0,10}giờ\\s{0,10})(\\d{1,2})?(?:\\s{0,10}(?:phút|p))?)?(?!\\d)");
    private static final Pattern SINGLE_TIME_PATTERN = Pattern.compile(
            "(?iu)(?:lúc\\s{1,10})?(\\d{1,2})(?:(?:h|\\s{0,10}giờ\\s{0,10})(\\d{1,2})?(?:\\s{0,10}(?:phút|p))?|:(\\d{2}))(?!\\d)");
    private static final Pattern DURATION_PATTERN = Pattern.compile(
            "(?iu)(?:trong\\s{1,10})?(\\d{1,4}(?:[.,]\\d{1,4})?)\\s{0,10}(phút|p|tiếng|giờ|g)(?=\\s|$)");

    /** Từ khóa → bộ lịch gợi ý (BUG-02). Thứ tự quan trọng: khớp đầu tiên thắng. */
    private static final List<Map.Entry<String, Pattern>> CALENDAR_HINTS = List.of(
            Map.entry(
                    "cal-holidays",
                    Pattern.compile("(?iu)(?:^|\\s)(sinh nhật|ngày lễ|lễ hội|tết|giỗ|kỷ niệm)(?=\\s|$)")),
            Map.entry(
                    "cal-study",
                    Pattern.compile("(?iu)(?:^|\\s)(học|ôn|ôn tập|thi|đồ án|bài tập|luận văn|khóa học|lớp)(?=\\s|$)")),
            Map.entry(
                    "cal-work",
                    Pattern.compile(
                            "(?iu)(?:^|\\s)(họp|meeting|review|khách hàng|dự án|sprint|stand-up|standup|phỏng vấn|công việc)(?=\\s|$)")));

    private final CalendarEngineService engine;

    public VietnameseScheduleParser(CalendarEngineService engine) {
        this.engine = engine;
    }

    /**
     * Bộ lịch gợi ý cho câu Gõ nhanh: task → Việc cần làm; theo từ khóa → Ngày lễ / Học tập / Công việc; còn lại → Lịch
     * cá nhân. Chỉ gợi ý bộ lịch người dùng đang có.
     */
    static String suggestCalendarId(String text, String kind, List<UserCalendar> calendars) {
        List<UserCalendar> available = calendars == null ? List.of() : calendars;
        java.util.function.Predicate<String> has = id -> available.stream().anyMatch(c -> id.equals(c.getId()));
        if ("task".equals(kind) && has.test("cal-tasks")) {
            return "cal-tasks";
        }
        for (Map.Entry<String, Pattern> hint : CALENDAR_HINTS) {
            if (hint.getValue().matcher(text).find() && has.test(hint.getKey())) {
                return hint.getKey();
            }
        }
        if (has.test("cal-personal") || available.isEmpty()) {
            return "cal-personal";
        }
        return available.get(0).getId();
    }

    public ParsedSchedule parse(String rawInput, String baseDateStr) {
        return parse(rawInput, baseDateStr, baseDateStr, List.of(), List.of());
    }

    public ParsedSchedule parse(String rawInput, String baseDateStr, String defaultDateStr) {
        return parse(rawInput, baseDateStr, defaultDateStr, List.of(), List.of());
    }

    /**
     * Phân tích câu Gõ nhanh.
     *
     * @param baseDateStr ngày hôm nay của người dùng: mốc cho "thứ X", "ngày mai", "hôm nay"... (BUG-01)
     * @param defaultDateStr ngày dùng khi câu không nói ngày nào (thường là ngày đang xem); null thì dùng baseDateStr
     */
    public ParsedSchedule parse(
            String rawInput,
            String baseDateStr,
            String defaultDateStr,
            List<CalendarItem> existingItems,
            List<UserCalendar> calendars) {
        String normalizedRaw = rawInput == null ? "" : Normalizer.normalize(rawInput.trim(), Normalizer.Form.NFC);
        if (normalizedRaw.length() > MAX_INPUT_CHARS) {
            throw new ValidationException("text", "Câu gõ nhanh tối đa " + MAX_INPUT_CHARS + " ký tự.");
        }
        String text = normalizedRaw;
        String fallbackDate = (defaultDateStr == null || defaultDateStr.isBlank()) ? baseDateStr : defaultDateStr;
        String startDate = fallbackDate;
        String endDate = fallbackDate;
        int startMins = 9 * 60;
        int endMins = 10 * 60;
        boolean hasExplicitStart = false;
        boolean hasExplicitEnd = false;
        int durationMins = 60;
        boolean allDay = false;
        String recurrence = "none";
        String location = "";
        List<String> notes = new ArrayList<>();

        String kind = TASK_HINT_PATTERN.matcher(text.toLowerCase(Locale.ROOT)).find() ? "task" : "event";

        // 1. Tách địa điểm ("tại ..." hoặc "ở ...")
        Matcher locMatcher = LOCATION_PATTERN.matcher(text);
        if (locMatcher.find()) {
            location = locMatcher.group(1).trim();
            text = replaceFirstLiteral(text, locMatcher.group(0), " ");
            notes.add("Vị trí: " + location);
        }

        // 2. Quy tắc lặp lại
        if (DAILY_PATTERN.matcher(text).find()) {
            recurrence = "daily";
            text = DAILY_PATTERN.matcher(text).replaceAll(" ");
            notes.add("Lặp hằng ngày");
        } else if (WEEKDAYS_PATTERN.matcher(text).find()) {
            recurrence = "weekdays";
            text = WEEKDAYS_PATTERN.matcher(text).replaceAll(" ");
            notes.add("Lặp T2 – T6");
        } else if (WEEKLY_PATTERN.matcher(text).find()) {
            recurrence = "weekly";
            text = WEEKLY_PATTERN.matcher(text).replaceAll(" ");
            notes.add("Lặp hằng tuần");
        } else if (MONTHLY_PATTERN.matcher(text).find()) {
            recurrence = "monthly";
            text = MONTHLY_PATTERN.matcher(text).replaceAll(" ");
            notes.add("Lặp hằng tháng");
        } else if (YEARLY_PATTERN.matcher(text).find()) {
            recurrence = "yearly";
            text = YEARLY_PATTERN.matcher(text).replaceAll(" ");
            notes.add("Lặp hằng năm");
        }

        // 3. Từ khóa "cả ngày" quy đổi sang 08:00 – 18:00 (allDay = false)
        if (ALL_DAY_PATTERN.matcher(text).find()) {
            startMins = 8 * 60;
            endMins = 18 * 60;
            hasExplicitStart = true;
            hasExplicitEnd = true;
            text = ALL_DAY_PATTERN.matcher(text).replaceAll(" ");
            notes.add("08:00 – 18:00");
        }

        // 4. Khoảng ngày hoặc ngày đơn
        LocalDate baseDt = CalendarEngineService.parseDate(baseDateStr);
        int baseYear = baseDt.getYear();
        Matcher dateRangeMatcher = DATE_RANGE_PATTERN.matcher(text);
        if (dateRangeMatcher.find()) {
            int d1 = Integer.parseInt(dateRangeMatcher.group(1));
            int m1 = Integer.parseInt(dateRangeMatcher.group(2));
            int d2 = Integer.parseInt(dateRangeMatcher.group(3));
            int m2 = Integer.parseInt(dateRangeMatcher.group(4));
            if (m1 >= 1 && m1 <= 12 && d1 >= 1 && d1 <= 31 && m2 >= 1 && m2 <= 12 && d2 >= 1 && d2 <= 31) {
                startDate = String.format("%04d-%02d-%02d", baseYear, m1, d1);
                endDate = String.format("%04d-%02d-%02d", baseYear, m2, d2);
                if (endDate.compareTo(startDate) < 0) {
                    endDate = startDate;
                }
                text = replaceFirstLiteral(text, dateRangeMatcher.group(0), " ");
                notes.add("Nhiều ngày (" + d1 + "/" + m1 + " → " + d2 + "/" + m2 + ")");
            }
        } else {
            Matcher singleDateMatcher = SINGLE_DATE_PATTERN.matcher(text);
            if (singleDateMatcher.find()) {
                int d = Integer.parseInt(singleDateMatcher.group(1));
                int m = Integer.parseInt(singleDateMatcher.group(2));
                if (m >= 1 && m <= 12 && d >= 1 && d <= 31) {
                    startDate = String.format("%04d-%02d-%02d", baseYear, m, d);
                    endDate = startDate;
                    text = replaceFirstLiteral(text, singleDateMatcher.group(0), " ");
                }
            } else if (TOMORROW_PATTERN.matcher(text).find()) {
                startDate = CalendarEngineService.addDays(baseDateStr, 1);
                endDate = startDate;
                text = TOMORROW_PATTERN.matcher(text).replaceAll(" ");
            } else if (DAY_AFTER_PATTERN.matcher(text).find()) {
                startDate = CalendarEngineService.addDays(baseDateStr, 2);
                endDate = startDate;
                text = DAY_AFTER_PATTERN.matcher(text).replaceAll(" ");
            } else if (TODAY_PATTERN.matcher(text).find()) {
                startDate = baseDateStr;
                endDate = baseDateStr;
                text = TODAY_PATTERN.matcher(text).replaceAll(" ");
            } else {
                Matcher wdMatcher = WEEKDAY_PATTERN.matcher(text);
                if (wdMatcher.find()) {
                    int targetMonIdx;
                    if (wdMatcher.group(1) != null) {
                        targetMonIdx = Integer.parseInt(wdMatcher.group(1)) - 2;
                    } else if (wdMatcher.group(2) != null) {
                        targetMonIdx = Integer.parseInt(wdMatcher.group(2)) - 2;
                    } else {
                        targetMonIdx = 6;
                    }
                    int curMonIdx = CalendarEngineService.getMondayIndex(baseDateStr);
                    int delta = targetMonIdx - curMonIdx;
                    if (delta < 0) {
                        delta += 7;
                    }
                    startDate = CalendarEngineService.addDays(baseDateStr, delta);
                    endDate = startDate;
                    text = replaceFirstLiteral(text, wdMatcher.group(0), " ");
                }
            }
        }

        // 5. Khoảng giờ hoặc giờ đơn
        Matcher timeRangeMatcher = TIME_RANGE_PATTERN.matcher(text);
        if (timeRangeMatcher.find() && hasTimeMarker(timeRangeMatcher.group(0))) {
            int sh = Integer.parseInt(timeRangeMatcher.group(1));
            int sm = timeRangeMatcher.group(2) != null ? Integer.parseInt(timeRangeMatcher.group(2)) : 0;
            int eh = Integer.parseInt(timeRangeMatcher.group(3));
            int em = timeRangeMatcher.group(4) != null ? Integer.parseInt(timeRangeMatcher.group(4)) : 0;
            if (sh >= 0 && sh <= 23 && eh >= 0 && eh <= 23) {
                startMins = sh * 60 + Math.min(59, sm);
                endMins = eh * 60 + Math.min(59, em);
                if (endMins <= startMins) {
                    endMins = Math.min(23 * 60 + 55, startMins + 60);
                }
                hasExplicitStart = true;
                hasExplicitEnd = true;
                text = replaceFirstLiteral(text, timeRangeMatcher.group(0), " ");
            }
        } else {
            Matcher singleTimeMatcher = SINGLE_TIME_PATTERN.matcher(text);
            if (singleTimeMatcher.find()) {
                int h = Integer.parseInt(singleTimeMatcher.group(1));
                int m = singleTimeMatcher.group(2) != null
                        ? Integer.parseInt(singleTimeMatcher.group(2))
                        : (singleTimeMatcher.group(3) != null ? Integer.parseInt(singleTimeMatcher.group(3)) : 0);
                if (h >= 0 && h <= 23) {
                    startMins = h * 60 + Math.min(59, m);
                    hasExplicitStart = true;
                    text = replaceFirstLiteral(text, singleTimeMatcher.group(0), " ");
                }
            }
        }

        // 6. Thời lượng ("45p", "30 phút", "2 tiếng", "1.5 giờ")
        Matcher durMatcher = DURATION_PATTERN.matcher(text);
        if (durMatcher.find()) {
            double val = Double.parseDouble(durMatcher.group(1).replace(',', '.'));
            String unit = durMatcher.group(2).toLowerCase(Locale.ROOT);
            if (val > 0) {
                durationMins = ("p".equals(unit) || "phút".equals(unit))
                        ? (int) Math.round(val)
                        : (int) Math.round(val * 60.0);
                text = replaceFirstLiteral(text, durMatcher.group(0), " ");
            }
        }

        // Gợi ý buổi nếu chưa nhập giờ cụ thể
        if (!hasExplicitStart && !allDay) {
            String lowerText = text.toLowerCase(Locale.ROOT);
            if (hasWord(lowerText, "sáng")) {
                startMins = 8 * 60 + 30;
            } else if (hasWord(lowerText, "chiều")) {
                startMins = 14 * 60;
            } else if (hasWord(lowerText, "tối")) {
                startMins = 19 * 60 + 30;
            }
        }

        if (!hasExplicitEnd) {
            endMins = Math.min(23 * 60 + 55, startMins + Math.max(15, durationMins));
        }

        String cleanTitle = stripEdgePunctuation(collapseWhitespace(text));

        ParsedSchedule result = new ParsedSchedule();
        result.setTitle(cleanTitle.isEmpty() ? normalizedRaw : cleanTitle);
        result.setStartDate(startDate);
        result.setEndDate(endDate);
        result.setStartTime(CalendarEngineService.minutesToTimeStr(startMins));
        result.setEndTime(CalendarEngineService.minutesToTimeStr(endMins));
        result.setAllDay(false);
        result.setRecurrence(recurrence);
        result.setLocation(location);
        result.setKind(kind);
        result.setConfidenceNotes(notes);
        result.setSuggestedCalendarId(suggestCalendarId(normalizedRaw, kind, calendars));

        // Kiểm tra trùng khung giờ trực tiếp với dữ liệu Backend
        if (existingItems != null && !existingItems.isEmpty() && calendars != null && !calendars.isEmpty()) {
            List<ExpandedOccurrence> dayOccs =
                    engine.expandItemsInRange(existingItems, calendars, startDate, startDate);
            for (ExpandedOccurrence occ : dayOccs) {
                int oS = CalendarEngineService.parseTimeToMinutes(occ.getItem().getStartTime(), 9 * 60);
                int oE = Math.max(
                        oS + 15,
                        CalendarEngineService.parseTimeToMinutes(occ.getItem().getEndTime(), oS + 60));
                if (startMins < oE && oS < endMins) {
                    result.setConflictItem(occ.getItem());
                    break;
                }
            }
        }

        return result;
    }

    /** {@code word} đứng riêng (cách bằng khoảng trắng hoặc ở đầu / cuối câu); không dùng regex. */
    private static boolean hasWord(String text, String word) {
        for (String token : collapseWhitespace(text).split(" ")) {
            if (token.equals(word)) {
                return true;
            }
        }
        return false;
    }

    /** Gộp mọi chuỗi khoảng trắng thành một dấu cách, bỏ khoảng trắng hai đầu; chạy tuyến tính. */
    private static String collapseWhitespace(String text) {
        StringBuilder out = new StringBuilder(text.length());
        boolean pendingSpace = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                pendingSpace = out.length() > 0;
            } else {
                if (pendingSpace) {
                    out.append(' ');
                    pendingSpace = false;
                }
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Bỏ gạch nối, dấu phẩy, hai chấm và khoảng trắng thừa ở hai đầu tiêu đề. */
    private static String stripEdgePunctuation(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && isEdgeChar(text.charAt(start))) {
            start++;
        }
        while (end > start && isEdgeChar(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    private static boolean isEdgeChar(char c) {
        return c == '-' || c == '–' || c == ',' || c == ':' || Character.isWhitespace(c);
    }

    private boolean hasTimeMarker(String matched) {
        String lower = matched.toLowerCase(Locale.ROOT);
        return lower.contains("h")
                || lower.contains(":")
                || lower.contains("giờ")
                || lower.contains("đến")
                || lower.contains("tới");
    }

    private String replaceFirstLiteral(String source, String target, String replacement) {
        int idx = source.indexOf(target);
        if (idx < 0) {
            return source;
        }
        return source.substring(0, idx) + replacement + source.substring(idx + target.length());
    }
}
