package com.flowplan.schedule.domain;

import java.util.List;
import java.util.Optional;

/**
 * Giao diện tầng truy cập dữ liệu (Repository Pattern) cho FlowPlan Backend.
 * Giúp tách biệt hoàn toàn nghiệp vụ khỏi cơ chế lưu trữ (JSON file / Database / In-memory).
 */
public interface ScheduleRepository {

    List<CalendarItem> findAllItems();

    Optional<CalendarItem> findItemById(String id);

    CalendarItem saveItem(CalendarItem item);

    boolean deleteItem(String id);

    /** Lưu nhiều sự kiện cùng lúc; kho hỗ trợ transaction thì lưu tất cả hoặc không lưu gì (ARCH-09). */
    default List<CalendarItem> saveItems(List<CalendarItem> items) {
        return items.stream().map(this::saveItem).toList();
    }

    List<UserCalendar> findAllCalendars();

    Optional<UserCalendar> findCalendarById(String id);

    UserCalendar saveCalendar(UserCalendar calendar);

    boolean deleteCalendar(String id);

    void deleteItemsByCalendarId(String calendarId);

    /** Xóa bộ lịch cùng mọi sự kiện của nó; trả {@code false} nếu không có bộ lịch này (ARCH-09). */
    default boolean deleteCalendarWithItems(String calendarId) {
        if (!deleteCalendar(calendarId)) {
            return false;
        }
        deleteItemsByCalendarId(calendarId);
        return true;
    }

    void resetToDefaultData();

    default void resetToDefaultData(String baseDate) {
        resetToDefaultData();
    }

    default void seedFreshUserWorkspace(String baseDate) {
        resetToDefaultData(baseDate);
    }
}
