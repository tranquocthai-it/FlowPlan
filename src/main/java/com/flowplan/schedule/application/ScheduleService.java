package com.flowplan.schedule.application;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ScheduleRepository;
import com.flowplan.schedule.domain.UserCalendar;
import com.flowplan.shared.error.ConflictException;
import com.flowplan.shared.error.NotFoundException;
import com.flowplan.shared.error.ValidationException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Tầng dịch vụ nghiệp vụ chính quản lý CRUD Sự kiện, Việc cần làm và Bộ lịch.
 */
public class ScheduleService {

    private static final Pattern CLIENT_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final ScheduleRepository repository;
    private final ScheduleValidator validator;

    public ScheduleService(ScheduleRepository repository, ScheduleValidator validator) {
        this.repository = repository;
        this.validator = validator;
    }

    public List<CalendarItem> listItems(String searchQuery) {
        List<CalendarItem> all = repository.findAllItems();
        if (searchQuery == null || searchQuery.isBlank()) {
            return all;
        }
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<CalendarItem> matched = new ArrayList<>();
        for (CalendarItem it : all) {
            boolean guestHit = it.getGuests().stream()
                    .anyMatch(g -> g != null && g.toLowerCase(Locale.ROOT).contains(q));
            if (it.getTitle().toLowerCase(Locale.ROOT).contains(q)
                    || it.getDescription().toLowerCase(Locale.ROOT).contains(q)
                    || it.getLocation().toLowerCase(Locale.ROOT).contains(q)
                    || guestHit) {
                matched.add(it);
            }
        }
        matched.sort(Comparator.comparing(CalendarItem::getStartDate));
        return matched;
    }

    public CalendarItem getItemOrThrow(String id) {
        return repository
                .findItemById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sự kiện với mã: " + id));
    }

    public CalendarItem createItem(CalendarItem item) {
        validator.validateItem(item);
        CalendarItem prepared = item.copy();
        prepared.setTitle(prepared.getTitle().trim());
        if (prepared.isAllDay()) {
            prepared.setStartTime("00:00");
            prepared.setEndTime("23:59");
        }
        if (prepared.getEndDate() == null || prepared.getEndDate().isBlank()) {
            prepared.setEndDate(prepared.getStartDate());
        }
        if (prepared.getId() == null || prepared.getId().isBlank()) {
            String prefix = "task".equals(prepared.getKind()) ? "task-" : "evt-";
            prepared.setId(prefix + UUID.randomUUID().toString().substring(0, 8));
        } else {
            // Client gửi mã khi Hoàn tác xóa (tạo lại đúng mã cũ). Không cho tạo đè sự kiện đang có (ARCH-11).
            if (!CLIENT_ID.matcher(prepared.getId()).matches()) {
                throw new ValidationException("id", "Mã sự kiện chỉ gồm chữ, số, '-' hoặc '_' (tối đa 64 ký tự).");
            }
            if (repository.findItemById(prepared.getId()).isPresent()) {
                throw new ConflictException("Sự kiện với mã " + prepared.getId() + " đã tồn tại.");
            }
        }
        prepared.setVersion(null);
        return repository.saveItem(prepared);
    }

    public CalendarItem updateItem(String id, CalendarItem updated) {
        getItemOrThrow(id);
        validator.validateItem(updated);
        CalendarItem prepared = updated.copy();
        prepared.setId(id);
        prepared.setTitle(prepared.getTitle().trim());
        if (prepared.isAllDay()) {
            prepared.setStartTime("00:00");
            prepared.setEndTime("23:59");
        }
        if (prepared.getEndDate() == null || prepared.getEndDate().isBlank()) {
            prepared.setEndDate(prepared.getStartDate());
        }
        return repository.saveItem(prepared);
    }

    public CalendarItem moveOrResizeItem(String id, String newStartDate, String newStartTime, String newEndTime) {
        return moveOrResizeItem(id, null, newStartDate, newStartTime, newEndTime);
    }

    /**
     * Dời lịch hoặc giãn thời lượng:
     * - Với lịch đơn 1 ngày: cập nhật trực tiếp ngày và khung giờ.
     * - Với lịch lặp hoặc lịch nhiều ngày khi người dùng kéo thả 1 thẻ cụ thể (có originDate):
     *   chỉ tách riêng đúng ngày đang kéo (thêm EXDATE vào lịch gốc & tạo bản đơn ở vị trí mới)
     *   để tuyệt đối KHÔNG làm dịch chuyển hay xóa mất các thẻ lịch bên trái / bên phải!
     */
    public CalendarItem moveOrResizeItem(
            String id, String originDate, String newStartDate, String newStartTime, String newEndTime) {
        CalendarItem existing = getItemOrThrow(id);
        int span = Math.max(0, CalendarEngineService.diffDays(existing.getStartDate(), existing.getEndDate()));
        boolean isRecurring = !"none".equals(existing.getRecurrence());
        boolean isMultiDay = span > 0;

        if ((isRecurring || isMultiDay) && originDate != null && !originDate.isBlank()) {
            // Tạo thẻ đơn mới tại vị trí đích trước khi tách ngày gốc để đảm bảo validate hợp lệ
            CalendarItem detached = existing.copy();
            detached.setId(("task".equals(existing.getKind()) ? "task-" : "evt-")
                    + UUID.randomUUID().toString().substring(0, 8));
            detached.setStartDate(newStartDate);
            detached.setEndDate(newStartDate);
            detached.setStartTime(newStartTime);
            detached.setEndTime(newEndTime);
            detached.setRecurrence("none");
            detached.setRecurrenceUntil(null);
            detached.setExcludedDates(new ArrayList<>());
            detached.setCompleted(existing.getCompletedDates().contains(originDate) || existing.isCompleted());
            detached.setCompletedDates(new ArrayList<>());
            validator.validateItem(detached);

            // Đánh dấu ngoại lệ (EXDATE) cho đúng ngày originDate ở chuỗi gốc -> các ngày bên trái/phải giữ nguyên 100%
            // Ghi chuỗi gốc và thẻ tách trong cùng một transaction (ARCH-09): không bao giờ mất hoặc nhân đôi buổi.
            List<String> excluded = new ArrayList<>(existing.getExcludedDates());
            if (!excluded.contains(originDate)) {
                excluded.add(originDate);
                existing.setExcludedDates(excluded);
                return repository.saveItems(List.of(existing, detached)).get(1);
            }
            return repository.saveItem(detached);
        }

        existing.setStartDate(newStartDate);
        existing.setEndDate(CalendarEngineService.addDays(newStartDate, span));
        existing.setStartTime(newStartTime);
        existing.setEndTime(newEndTime);
        validator.validateItem(existing);
        return repository.saveItem(existing);
    }

    public CalendarItem duplicateItem(String id, String occStartDate, String occEndDate) {
        CalendarItem source = getItemOrThrow(id);
        CalendarItem clone = source.copy();
        clone.setId("evt-" + UUID.randomUUID().toString().substring(0, 8));
        clone.setTitle(source.getTitle() + " (Bản sao)");
        if (occStartDate != null && !occStartDate.isBlank()) {
            clone.setStartDate(occStartDate);
        }
        if (occEndDate != null && !occEndDate.isBlank()) {
            clone.setEndDate(occEndDate);
        }
        clone.setRecurrence("none");
        clone.setRecurrenceUntil(null);
        return repository.saveItem(clone);
    }

    public CalendarItem toggleTaskComplete(String id, String occurrenceDate) {
        CalendarItem item = getItemOrThrow(id);
        if ("none".equals(item.getRecurrence()) || occurrenceDate == null || occurrenceDate.isBlank()) {
            item.setCompleted(!item.isCompleted());
        } else {
            List<String> dates = new ArrayList<>(item.getCompletedDates());
            if (dates.contains(occurrenceDate)) {
                dates.remove(occurrenceDate);
            } else {
                dates.add(occurrenceDate);
            }
            item.setCompletedDates(dates);
        }
        return repository.saveItem(item);
    }

    /** Bỏ riêng buổi ngày {@code date} khỏi chuỗi lặp / sự kiện nhiều ngày (ARCH-11). */
    public CalendarItem excludeOccurrence(String id, String date) {
        String day = requireDate(date);
        CalendarItem item = getItemOrThrow(id);
        List<String> excluded = new ArrayList<>(item.getExcludedDates());
        if (!excluded.contains(day)) {
            excluded.add(day);
        }
        item.setExcludedDates(excluded);
        return repository.saveItem(item);
    }

    /** Khôi phục buổi ngày {@code date} đã bỏ (Hoàn tác, ARCH-11). */
    public CalendarItem restoreOccurrence(String id, String date) {
        String day = requireDate(date);
        CalendarItem item = getItemOrThrow(id);
        List<String> excluded = new ArrayList<>(item.getExcludedDates());
        excluded.remove(day);
        item.setExcludedDates(excluded);
        return repository.saveItem(item);
    }

    private static String requireDate(String date) {
        try {
            return LocalDate.parse(date == null ? "" : date.trim()).toString();
        } catch (DateTimeParseException ex) {
            throw new ValidationException("date", "Ngày phải có dạng YYYY-MM-DD.");
        }
    }

    public void deleteItem(String id) {
        boolean deleted = repository.deleteItem(id);
        if (!deleted) {
            throw new NotFoundException("Không tìm thấy sự kiện để xóa: " + id);
        }
    }

    public List<UserCalendar> listCalendars() {
        return repository.findAllCalendars();
    }

    public UserCalendar createCalendar(String name, String color) {
        UserCalendar cal = new UserCalendar(
                "cal-" + UUID.randomUUID().toString().substring(0, 8),
                name != null ? name.trim() : "",
                color != null ? color.trim() : "#0284C7",
                true,
                false);
        validator.validateCalendar(cal);
        return repository.saveCalendar(cal);
    }

    public UserCalendar toggleCalendarVisibility(String id) {
        UserCalendar cal = repository
                .findCalendarById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bộ lịch: " + id));
        cal.setVisible(!cal.isVisible());
        return repository.saveCalendar(cal);
    }

    public UserCalendar updateCalendarColor(String id, String color) {
        UserCalendar cal = repository
                .findCalendarById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bộ lịch: " + id));
        cal.setColor(color);
        validator.validateCalendar(cal);
        return repository.saveCalendar(cal);
    }

    public void deleteCalendar(String id) {
        if (!repository.deleteCalendarWithItems(id)) {
            throw new NotFoundException("Không tìm thấy bộ lịch để xóa: " + id);
        }
    }

    public void resetDemoData() {
        repository.resetToDefaultData();
    }

    public void resetDemoData(String baseDate) {
        repository.resetToDefaultData(baseDate);
    }

    public void seedFreshUserWorkspace(String baseDate) {
        repository.seedFreshUserWorkspace(baseDate);
    }
}
