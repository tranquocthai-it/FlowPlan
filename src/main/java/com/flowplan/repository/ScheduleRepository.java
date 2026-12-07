package com.flowplan.repository;

import com.flowplan.model.CalendarItem;
import com.flowplan.model.UserCalendar;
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

    List<UserCalendar> findAllCalendars();

    Optional<UserCalendar> findCalendarById(String id);

    UserCalendar saveCalendar(UserCalendar calendar);

    boolean deleteCalendar(String id);

    void deleteItemsByCalendarId(String calendarId);

    void resetToDefaultData();

    default void resetToDefaultData(String baseDate) {
        resetToDefaultData();
    }

    default void seedFreshUserWorkspace(String baseDate) {
        resetToDefaultData(baseDate);
    }
}
