package com.flowplan.service;

import com.flowplan.model.CalendarItem;
import com.flowplan.model.UserCalendar;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tầng kiểm tra tính hợp lệ dữ liệu nghiệp vụ phía Backend (Server-side Validation).
 * Bảo vệ hệ thống trước dữ liệu rỗng, sai định dạng ngày/giờ và vi phạm biên ngày/giờ.
 */
public class ScheduleValidator {

    private static final Pattern TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Set<String> VALID_KINDS = Set.of("event", "task");
    private static final Set<String> VALID_RECURRENCES = Set.of(
            "none", "daily", "weekly", "weekdays", "monthly", "yearly"
    );

    public void validateItem(CalendarItem item) {
        if (item == null) {
            throw new ValidationException("item", "Dữ liệu sự kiện không được rỗng.");
        }

        // TC-SCHEDULE-02: Chặn tiêu đề trống hoặc chỉ chứa khoảng trắng
        if (item.getTitle() == null || item.getTitle().trim().isEmpty()) {
            throw new ValidationException(
                    "title",
                    "Tiêu đề không được để trống hoặc chỉ chứa khoảng trắng."
            );
        }

        if (!VALID_KINDS.contains(item.getKind())) {
            throw new ValidationException("kind", "Loại mục lịch phải là 'event' hoặc 'task'.");
        }

        if (item.getCalendarId() == null || item.getCalendarId().isBlank()) {
            throw new ValidationException("calendarId", "Vui lòng chọn bộ lịch hợp lệ.");
        }

        LocalDate startDate = parseStrictDate(item.getStartDate(), "startDate", "Ngày bắt đầu không hợp lệ (định dạng YYYY-MM-DD).");
        String rawEndDate = (item.getEndDate() == null || item.getEndDate().isBlank())
                ? item.getStartDate()
                : item.getEndDate();
        LocalDate endDate = parseStrictDate(rawEndDate, "endDate", "Ngày kết thúc không hợp lệ (định dạng YYYY-MM-DD).");

        // TC-SCHEDULE-05: Ràng buộc giá trị biên ngày kết thúc >= ngày bắt đầu
        if (endDate.isBefore(startDate)) {
            throw new ValidationException("endDate", "Ngày kết thúc không được nhỏ hơn ngày bắt đầu.");
        }

        validateTimeFormat(item.getStartTime(), "startTime", "Giờ bắt đầu không hợp lệ (định dạng HH:mm).");
        validateTimeFormat(item.getEndTime(), "endTime", "Giờ kết thúc không hợp lệ (định dạng HH:mm).");

        int startMins = CalendarEngineService.parseTimeToMinutes(item.getStartTime(), -1);
        int endMins = CalendarEngineService.parseTimeToMinutes(item.getEndTime(), -1);
        if (endMins <= startMins) {
            throw new ValidationException("endTime", "Giờ kết thúc phải lớn hơn giờ bắt đầu.");
        }

        if (!VALID_RECURRENCES.contains(item.getRecurrence())) {
            throw new ValidationException("recurrence", "Quy tắc lặp lại không hợp lệ.");
        }

        if (item.getRecurrenceUntil() != null && !item.getRecurrenceUntil().isBlank()) {
            LocalDate untilDate = parseStrictDate(
                    item.getRecurrenceUntil(),
                    "recurrenceUntil",
                    "Ngày kết thúc lặp không hợp lệ (định dạng YYYY-MM-DD)."
            );
            if (untilDate.isBefore(startDate)) {
                throw new ValidationException(
                        "recurrenceUntil",
                        "Ngày kết thúc lặp không được nhỏ hơn ngày bắt đầu."
                );
            }
        }
    }

    public void validateCalendar(UserCalendar calendar) {
        if (calendar == null) {
            throw new ValidationException("calendar", "Dữ liệu bộ lịch không được rỗng.");
        }
        if (calendar.getName() == null || calendar.getName().trim().isEmpty()) {
            throw new ValidationException("name", "Tên bộ lịch không được để trống.");
        }
        if (calendar.getColor() == null || !HEX_COLOR_PATTERN.matcher(calendar.getColor().trim()).matches()) {
            throw new ValidationException("color", "Mã màu bộ lịch phải đúng định dạng Hex (#RRGGBB).");
        }
    }

    private LocalDate parseStrictDate(String dateStr, String field, String errorMessage) {
        if (dateStr == null || dateStr.isBlank()) {
            throw new ValidationException(field, errorMessage);
        }
        try {
            return LocalDate.parse(dateStr.trim());
        } catch (DateTimeParseException ex) {
            throw new ValidationException(field, errorMessage);
        }
    }

    private void validateTimeFormat(String timeStr, String field, String errorMessage) {
        if (timeStr == null || !TIME_PATTERN.matcher(timeStr.trim()).matches()) {
            throw new ValidationException(field, errorMessage);
        }
    }
}
