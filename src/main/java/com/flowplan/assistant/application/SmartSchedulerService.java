package com.flowplan.assistant.application;

import com.flowplan.assistant.domain.FreeSlot;
import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.assistant.domain.TimeConflict;
import com.flowplan.assistant.domain.WeeklyTimeDna;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ExpandedOccurrence;
import com.flowplan.schedule.domain.UserCalendar;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tầng nghiệp vụ Trí tuệ Lập lịch phía Backend:
 * 1. Phân tích câu lệnh Gõ nhanh tiếng Việt tự nhiên (TC-SCHEDULE-03, TC-SCHEDULE-04)
 * 2. Thống kê Time DNA tuần & Radar xung đột (TC-STUDIO-06, TC-STUDIO-07)
 * 3. Gợi ý khe rảnh tự động & khe trống gỡ xung đột 1 chạm (TC-STUDIO-07, TC-STUDIO-08)
 */
public class SmartSchedulerService {

    private static final Pattern TASK_HINT_PATTERN =
            Pattern.compile("(?iu)(?:^|\\s)(việc cần làm|task|nộp bài|nộp báo cáo|mua sắm|nhắc nhở)(?:\\s|$)");
    private static final Pattern LOCATION_PATTERN = Pattern.compile(
            "(?iu)(?:^|\\s)(?:tại|ở)\\s+([^,;]+?)(?=\\s+(?:lặp|mỗi|hàng|hằng|cả ngày|hôm nay|ngày mai|ngày kia|thứ\\s+[2-7]|chủ nhật|\\d{1,2}(?:[h:]|\\s*giờ)|\\d{1,2}/\\d{1,2})|$)");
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
            "(?iu)(?:từ\\s+)?(\\d{1,2})(?:(?:[h:]|\\s*giờ\\s*)(\\d{1,2})?(?:\\s*(?:phút|p))?)?\\s*(?:-|–|đến|tới)\\s*(\\d{1,2})(?:(?:[h:]|\\s*giờ\\s*)(\\d{1,2})?(?:\\s*(?:phút|p))?)?(?!\\d)");
    private static final Pattern SINGLE_TIME_PATTERN = Pattern.compile(
            "(?iu)(?:lúc\\s+)?(\\d{1,2})(?:(?:h|\\s*giờ\\s*)(\\d{1,2})?(?:\\s*(?:phút|p))?|:(\\d{2}))(?!\\d)");
    private static final Pattern DURATION_PATTERN =
            Pattern.compile("(?iu)(?:trong\\s+)?(\\d+(?:[.,]\\d+)?)\\s*(phút|p|tiếng|giờ|g)(?=\\s|$)");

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

    public SmartSchedulerService(CalendarEngineService engine) {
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

    public ParsedSchedule parseVietnameseScheduleText(String rawInput, String baseDateStr) {
        return parseVietnameseScheduleText(rawInput, baseDateStr, baseDateStr, List.of(), List.of());
    }

    public ParsedSchedule parseVietnameseScheduleText(String rawInput, String baseDateStr, String defaultDateStr) {
        return parseVietnameseScheduleText(rawInput, baseDateStr, defaultDateStr, List.of(), List.of());
    }

    /**
     * Phân tích câu Gõ nhanh.
     *
     * @param baseDateStr ngày hôm nay của người dùng: mốc cho "thứ X", "ngày mai", "hôm nay"... (BUG-01)
     * @param defaultDateStr ngày dùng khi câu không nói ngày nào (thường là ngày đang xem); null thì dùng baseDateStr
     */
    public ParsedSchedule parseVietnameseScheduleText(
            String rawInput,
            String baseDateStr,
            String defaultDateStr,
            List<CalendarItem> existingItems,
            List<UserCalendar> calendars) {
        String normalizedRaw = rawInput == null ? "" : Normalizer.normalize(rawInput.trim(), Normalizer.Form.NFC);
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
            if (lowerText.matches(".*(?:^|\\s)sáng(?:\\s|$).*")) {
                startMins = 8 * 60 + 30;
            } else if (lowerText.matches(".*(?:^|\\s)chiều(?:\\s|$).*")) {
                startMins = 14 * 60;
            } else if (lowerText.matches(".*(?:^|\\s)tối(?:\\s|$).*")) {
                startMins = 19 * 60 + 30;
            }
        }

        if (!hasExplicitEnd) {
            endMins = Math.min(23 * 60 + 55, startMins + Math.max(15, durationMins));
        }

        String cleanTitle = text.replaceAll("\\s+", " ")
                .replaceAll("^[-–,:\\s]+|[-–,:\\s]+$", "")
                .trim();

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

    /**
     * Phân tích Time DNA tuần hiện tại: tổng thời lượng, phân bổ bộ lịch, ngày bận nhất,
     * cảnh báo quá tải (>= 6 giờ/ngày) và danh sách cặp trùng khung giờ kèm gợi ý gỡ tự động.
     */
    public WeeklyTimeDna analyzeWeeklyTimeDna(
            List<CalendarItem> items, List<UserCalendar> calendars, String selectedDate) {
        String weekStart = CalendarEngineService.getStartOfWeek(selectedDate);
        String weekEnd = CalendarEngineService.addDays(weekStart, 6);
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(items, calendars, weekStart, weekEnd);

        Map<String, Integer> calMinutes = new HashMap<>();
        Map<String, Integer> calCounts = new HashMap<>();
        Map<String, Integer> dayMinutes = new HashMap<>();
        Map<String, List<TimedSlot>> timedByDay = new HashMap<>();

        for (int i = 0; i < 7; i++) {
            String d = CalendarEngineService.addDays(weekStart, i);
            dayMinutes.put(d, 0);
            timedByDay.put(d, new ArrayList<>());
        }

        int totalMinutes = 0;

        for (ExpandedOccurrence occ : occs) {
            int s = CalendarEngineService.parseTimeToMinutes(occ.getItem().getStartTime(), 9 * 60);
            int rawE = CalendarEngineService.parseTimeToMinutes(occ.getItem().getEndTime(), s + 60);
            int e = Math.max(s + 15, rawE);
            int dur = e - s;

            String cur =
                    occ.getOccurrenceStartDate().compareTo(weekStart) < 0 ? weekStart : occ.getOccurrenceStartDate();
            String endDay = occ.getOccurrenceEndDate().compareTo(weekEnd) > 0 ? weekEnd : occ.getOccurrenceEndDate();
            int guard = 0;
            while (cur.compareTo(endDay) <= 0 && guard < 14) {
                guard++;
                totalMinutes += dur;
                calMinutes.merge(occ.getItem().getCalendarId(), dur, Integer::sum);
                calCounts.merge(occ.getItem().getCalendarId(), 1, Integer::sum);

                if (dayMinutes.containsKey(cur)) {
                    dayMinutes.put(cur, dayMinutes.get(cur) + dur);
                    timedByDay.get(cur).add(new TimedSlot(occ.getItem(), s, e));
                }
                cur = CalendarEngineService.addDays(cur, 1);
            }
        }

        List<WeeklyTimeDna.CalendarBreakdown> byCalendar = new ArrayList<>();
        for (UserCalendar c : calendars) {
            int m = calMinutes.getOrDefault(c.getId(), 0);
            if (c.isVisible() && m > 0) {
                int percent = totalMinutes > 0 ? (int) Math.round((m * 100.0) / totalMinutes) : 0;
                byCalendar.add(new WeeklyTimeDna.CalendarBreakdown(
                        c.getId(), c.getName(), c.getColor(), m, percent, calCounts.getOrDefault(c.getId(), 0)));
            }
        }
        byCalendar.sort(Comparator.comparingInt(WeeklyTimeDna.CalendarBreakdown::getMinutes)
                .reversed());

        WeeklyTimeDna.DaySummary busiestDay = null;
        List<WeeklyTimeDna.DaySummary> overloadedDays = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String d = CalendarEngineService.addDays(weekStart, i);
            int m = dayMinutes.getOrDefault(d, 0);
            String label = CalendarEngineService.WEEKDAY_LABELS_FULL[i] + " (" + d.substring(8, 10) + "/"
                    + d.substring(5, 7) + ")";
            if (busiestDay == null || m > busiestDay.getMinutes()) {
                busiestDay = new WeeklyTimeDna.DaySummary(d, label, m);
            }
            if (m >= 360) {
                overloadedDays.add(new WeeklyTimeDna.DaySummary(d, label, m));
            }
        }

        List<TimeConflict> conflicts = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String d = CalendarEngineService.addDays(weekStart, i);
            List<TimedSlot> list = timedByDay.getOrDefault(d, List.of());
            list.sort(Comparator.comparingInt(t -> t.start));
            for (int a = 0; a < list.size(); a++) {
                for (int b = a + 1; b < list.size(); b++) {
                    TimedSlot slotA = list.get(a);
                    TimedSlot slotB = list.get(b);
                    if (slotA.item.getId().equals(slotB.item.getId())) {
                        continue;
                    }
                    if (slotA.start < slotB.end && slotB.start < slotA.end) {
                        int durB = Math.max(30, slotB.end - slotB.start);
                        String[] suggestion =
                                findNextNonConflictingSlot(items, calendars, d, slotB.item.getId(), durB, slotA.end);
                        conflicts.add(new TimeConflict(
                                d,
                                slotA.item,
                                slotB.item,
                                CalendarEngineService.minutesToTimeStr(Math.max(slotA.start, slotB.start)),
                                CalendarEngineService.minutesToTimeStr(Math.min(slotA.end, slotB.end)),
                                suggestion != null ? suggestion[0] : null,
                                suggestion != null ? suggestion[1] : null));
                    }
                }
            }
        }

        WeeklyTimeDna dna = new WeeklyTimeDna();
        dna.setWeekStart(weekStart);
        dna.setWeekEnd(weekEnd);
        dna.setTotalMinutes(totalMinutes);
        dna.setByCalendar(byCalendar);
        dna.setBusiestDay((busiestDay != null && busiestDay.getMinutes() > 0) ? busiestDay : null);
        dna.setOverloadedDays(overloadedDays);
        dna.setConflicts(conflicts);
        return dna;
    }

    /**
     * Quét tự động các khe rảnh đẹp nhất trong tuần theo thời lượng và buổi ưu tiên.
     */
    public List<FreeSlot> findBestFreeSlots(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String selectedDate,
            int durationMins,
            String preferredPeriod) {
        String weekStart = CalendarEngineService.getStartOfWeek(selectedDate);
        String weekEnd = CalendarEngineService.addDays(weekStart, 6);
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(items, calendars, weekStart, weekEnd);

        int winStart;
        int winEnd;
        switch (preferredPeriod == null ? "all" : preferredPeriod) {
            case "morning" -> {
                winStart = 7 * 60 + 30;
                winEnd = 12 * 60;
            }
            case "afternoon" -> {
                winStart = 13 * 60;
                winEnd = 18 * 60;
            }
            case "evening" -> {
                winStart = 18 * 60;
                winEnd = 22 * 60;
            }
            default -> {
                winStart = 8 * 60;
                winEnd = 21 * 60;
            }
        }

        List<FreeSlot> suggestions = new ArrayList<>();

        for (int i = 0; i < 7; i++) {
            String dateStr = CalendarEngineService.addDays(weekStart, i);
            if (dateStr.compareTo(selectedDate) < 0) {
                continue;
            }

            List<int[]> busyIntervals = new ArrayList<>();
            for (ExpandedOccurrence o : occs) {
                if (o.getOccurrenceStartDate().compareTo(dateStr) <= 0
                        && dateStr.compareTo(o.getOccurrenceEndDate()) <= 0) {
                    int s = CalendarEngineService.parseTimeToMinutes(o.getItem().getStartTime(), 9 * 60);
                    int e = Math.max(
                            s + 15,
                            CalendarEngineService.parseTimeToMinutes(o.getItem().getEndTime(), s + 60));
                    busyIntervals.add(new int[] {s, e});
                }
            }
            busyIntervals.sort(Comparator.comparingInt(a -> a[0]));

            List<int[]> merged = new ArrayList<>();
            for (int[] interval : busyIntervals) {
                if (merged.isEmpty() || interval[0] > merged.get(merged.size() - 1)[1]) {
                    merged.add(new int[] {interval[0], interval[1]});
                } else {
                    int[] last = merged.get(merged.size() - 1);
                    last[1] = Math.max(last[1], interval[1]);
                }
            }

            int cursor = winStart;
            String weekdayLabel = CalendarEngineService.WEEKDAY_LABELS_FULL[i] + ", " + dateStr.substring(8, 10) + "/"
                    + dateStr.substring(5, 7);

            for (int[] busy : merged) {
                if (busy[0] > cursor) {
                    pushGap(suggestions, dateStr, weekdayLabel, cursor, busy[0], winStart, winEnd, durationMins);
                }
                cursor = Math.max(cursor, busy[1]);
            }
            if (winEnd > cursor) {
                pushGap(suggestions, dateStr, weekdayLabel, cursor, winEnd, winStart, winEnd, durationMins);
            }
        }

        return suggestions.size() > 8 ? new ArrayList<>(suggestions.subList(0, 8)) : suggestions;
    }

    /**
     * Tìm khung giờ gần nhất không bị trùng trong cùng ngày để gỡ xung đột 1 chạm.
     */
    public String[] findNextNonConflictingSlot(
            List<CalendarItem> items,
            List<UserCalendar> calendars,
            String dateStr,
            String targetItemId,
            int durationMins,
            int preferredStartMins) {
        List<ExpandedOccurrence> occs = engine.expandItemsInRange(items, calendars, dateStr, dateStr);
        List<int[]> busy = new ArrayList<>();
        for (ExpandedOccurrence o : occs) {
            if (o.getItem().getId().equals(targetItemId)) {
                continue;
            }
            int s = CalendarEngineService.parseTimeToMinutes(o.getItem().getStartTime(), 9 * 60);
            int e = Math.max(
                    s + 15, CalendarEngineService.parseTimeToMinutes(o.getItem().getEndTime(), s + 60));
            busy.add(new int[] {s, e});
        }
        busy.sort(Comparator.comparingInt(a -> a[0]));

        for (int candidate = Math.max(7 * 60, preferredStartMins);
                candidate + durationMins <= 22 * 60;
                candidate += 15) {
            int end = candidate + durationMins;
            boolean collides = false;
            for (int[] b : busy) {
                if (candidate < b[1] && b[0] < end) {
                    collides = true;
                    break;
                }
            }
            if (!collides) {
                return new String[] {
                    CalendarEngineService.minutesToTimeStr(candidate), CalendarEngineService.minutesToTimeStr(end)
                };
            }
        }
        return null;
    }

    private void pushGap(
            List<FreeSlot> suggestions,
            String dateStr,
            String weekdayLabel,
            int gapStart,
            int gapEnd,
            int winStart,
            int winEnd,
            int durationMins) {
        int s = Math.max(gapStart, winStart);
        int e = Math.min(gapEnd, winEnd);
        if (e - s >= durationMins) {
            String period = s < 12 * 60 ? "morning" : (s < 18 * 60 ? "afternoon" : "evening");
            suggestions.add(new FreeSlot(
                    dateStr,
                    weekdayLabel,
                    CalendarEngineService.minutesToTimeStr(s),
                    CalendarEngineService.minutesToTimeStr(s + durationMins),
                    e - s,
                    period));
        }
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

    private record TimedSlot(CalendarItem item, int start, int end) {}
}
