package com.flowplan.persistence;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ScheduleRepository;
import com.flowplan.shared.error.ConflictException;
import com.flowplan.shared.json.JsonMapper;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.testng.annotations.Test;

/**
 * ARCH-09 phần 2: sự kiện lưu trong bảng {@code fp_events} có cột thật, ngày hoàn thành / ngày tách chuỗi nằm ở
 * {@code fp_event_occurrence_overrides}; cập nhật dùng khóa lạc quan theo {@code version}.
 */
public class RelationalEventsIntegrationTest extends PostgresIntegrationSupport {

    @Test(description = "ARCH-09: V3 chuyển sự kiện cũ (cột payload JSON) sang cột thật, không mất trường nào")
    public void legacyPayloadRowsAreMigrated() throws Exception {
        String db = newDatabase();
        Flyway.configure()
                .dataSource(serverUrl + db, user, password)
                .locations("classpath:db/migration", "classpath:com/flowplan/persistence/migration")
                .target("2")
                .load()
                .migrate();
        CalendarItem weekly = weeklyStandup();
        CalendarItem task = new CalendarItem();
        task.setId("task-1");
        task.setKind("task");
        task.setTitle("Nộp báo cáo");
        task.setCalendarId("cal-personal");
        task.setAllDay(true);
        task.setStartDate("2026-12-12");
        task.setCompleted(true);
        insertLegacy(db, "usr-old", weekly);
        insertLegacy(db, "usr-old", task);
        execute(db, "INSERT INTO fp_calendars VALUES ('usr-old', 'cal-work', 0, '{\"id\":\"cal-work\"}')");

        ScheduleRepository repo = open(db).createUserScheduleRepository("usr-old", false);

        assertEquals(appliedVersions(db), ALL_VERSIONS);
        assertSameContent(repo.findItemById("evt-weekly").orElseThrow(), weekly);
        CalendarItem migratedTask = repo.findItemById("task-1").orElseThrow();
        assertEquals(migratedTask.getEndDate(), "2026-12-12", "thiếu endDate thì lấy bằng startDate");
        assertTrue(migratedTask.isCompleted());
        assertEquals(migratedTask.getVersion(), Integer.valueOf(0));

        try (Connection conn = connect(db);
                PreparedStatement ps = conn.prepareStatement(
                        "SELECT start_date, start_time FROM fp_events WHERE user_id = ? AND id = ?")) {
            ps.setString(1, "usr-old");
            ps.setString(2, "evt-weekly");
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(rs.getObject(1, LocalDate.class), LocalDate.of(2026, 12, 7));
                assertEquals(rs.getObject(2, LocalTime.class), LocalTime.of(8, 30));
            }
        }
        assertEquals(count(db, "SELECT COUNT(*) FROM fp_event_occurrence_overrides"), 3);
        assertEquals(
                count(db, "SELECT COUNT(*) FROM pg_indexes WHERE indexname = 'idx_fp_events_user_start'"),
                1,
                "cần index (user_id, start_date) cho truy vấn theo khoảng ngày");
    }

    @Test(description = "ARCH-09: hai người cùng sửa một sự kiện, người lưu sau với version cũ nhận ConflictException")
    public void staleVersionIsRejected() throws Exception {
        ScheduleRepository repo = open(newDatabase()).createUserScheduleRepository("usr-a", true);
        CalendarItem saved = repo.saveItem(weeklyStandup());
        assertEquals(saved.getVersion(), Integer.valueOf(0));

        CalendarItem first = repo.findItemById("evt-weekly").orElseThrow();
        CalendarItem second = repo.findItemById("evt-weekly").orElseThrow();
        first.setTitle("Họp đầu tuần (sửa lần 1)");
        assertEquals(repo.saveItem(first).getVersion(), Integer.valueOf(1));

        second.setTitle("Họp đầu tuần (sửa lần 2)");
        expectThrows(ConflictException.class, () -> repo.saveItem(second));

        CalendarItem current = repo.findItemById("evt-weekly").orElseThrow();
        assertEquals(current.getTitle(), "Họp đầu tuần (sửa lần 1)");
        assertEquals(current.getVersion(), Integer.valueOf(1));

        current.setVersion(null);
        current.setTitle("Ghi đè không kèm version");
        assertEquals(repo.saveItem(current).getVersion(), Integer.valueOf(2), "không gửi version thì vẫn lưu được");
    }

    @Test(description = "ARCH-09: lưu nhiều sự kiện trong một transaction, một bản lỗi thì không bản nào được lưu")
    public void saveItemsIsAtomic() throws Exception {
        ScheduleRepository repo = open(newDatabase()).createUserScheduleRepository("usr-a", true);
        CalendarItem ok = weeklyStandup();
        CalendarItem broken = weeklyStandup();
        broken.setId("evt-broken");
        broken.setCalendarId(null);

        expectThrows(RuntimeException.class, () -> repo.saveItems(List.of(ok, broken)));

        assertFalse(repo.findItemById("evt-weekly").isPresent(), "bản hợp lệ phải được hoàn tác cùng bản lỗi");
    }

    @Test(description = "ARCH-09: xóa sự kiện hoặc bộ lịch thì xóa luôn ngày ngoại lệ, không để dữ liệu mồ côi")
    public void deletesCascadeToOverrides() throws Exception {
        String db = newDatabase();
        ScheduleRepository repo = open(db).createUserScheduleRepository("usr-a", true);
        repo.saveItem(weeklyStandup());
        CalendarItem other = weeklyStandup();
        other.setId("evt-other");
        repo.saveItem(other);

        assertTrue(repo.deleteItem("evt-weekly"));
        assertEquals(count(db, "SELECT COUNT(*) FROM fp_event_occurrence_overrides WHERE event_id = 'evt-weekly'"), 0);

        assertTrue(repo.deleteCalendarWithItems("cal-work"));
        assertFalse(repo.findItemById("evt-other").isPresent());
        assertFalse(repo.findCalendarById("cal-work").isPresent());
        assertEquals(count(db, "SELECT COUNT(*) FROM fp_event_occurrence_overrides"), 0);
    }

    private static CalendarItem weeklyStandup() {
        CalendarItem item = new CalendarItem();
        item.setId("evt-weekly");
        item.setTitle("Họp đầu tuần");
        item.setCalendarId("cal-work");
        item.setColorOverride("#123456");
        item.setStartDate("2026-12-07");
        item.setEndDate("2026-12-07");
        item.setStartTime("08:30");
        item.setEndTime("09:15");
        item.setRecurrence("weekly");
        item.setRecurrenceUntil("2027-03-01");
        item.setLocation("Phòng 3");
        item.setVideoLink("https://meet.example.com/abc");
        item.setGuests(List.of("an@example.com", "binh@example.com"));
        item.setReminders(List.of(10, 60));
        item.setAvailability("free");
        item.setVisibility("private");
        item.setDescription("Chốt việc tuần");
        item.setCompletedDates(List.of("2026-12-07"));
        item.setExcludedDates(List.of("2026-12-14", "2026-12-21"));
        return item;
    }

    private void insertLegacy(String db, String userId, CalendarItem item) throws Exception {
        try (Connection conn = connect(db);
                PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO fp_items (user_id, id, calendar_id, start_date, payload) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, userId);
            ps.setString(2, item.getId());
            ps.setString(3, item.getCalendarId());
            ps.setString(4, item.getStartDate());
            ps.setString(5, JsonMapper.get().writeValueAsString(item));
            ps.executeUpdate();
        }
    }

    /** So mọi trường nghiệp vụ qua JSON, bỏ qua {@code version} do kho lưu quản lý. */
    private static void assertSameContent(CalendarItem actual, CalendarItem expected) throws Exception {
        CalendarItem a = actual.copy();
        CalendarItem e = expected.copy();
        a.setVersion(null);
        e.setVersion(null);
        assertEquals(
                JsonMapper.get().readTree(JsonMapper.get().writeValueAsString(a)),
                JsonMapper.get().readTree(JsonMapper.get().writeValueAsString(e)));
    }
}
