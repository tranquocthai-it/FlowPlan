package com.flowplan.persistence;

import static org.testng.Assert.assertEquals;

import com.flowplan.auth.domain.UserAccount;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ScheduleRepository;
import org.testng.annotations.Test;

/**
 * ARCH-09: schema PostgreSQL do Flyway quản lý. Chạy trên PostgreSQL thật: Testcontainers khi có Docker (CI), hoặc
 * máy chủ chỉ định bằng {@code -Dflowplan.test.postgres=jdbc:postgresql://host:port/} (user / mật khẩu qua
 * {@code flowplan.test.postgres.user}, {@code .password}). Mỗi test dùng một database riêng.
 */
public class JdbcDataStoreIntegrationTest extends PostgresIntegrationSupport {

    @Test(
            description =
                    "ARCH-09: database trống được Flyway tạo đủ bảng; tài khoản, bộ lịch, sự kiện lưu và đọc lại được")
    public void freshDatabaseIsMigrated() throws Exception {
        String db = newDatabase();
        JdbcDataStore store = open(db);

        assertEquals(appliedVersions(db), ALL_VERSIONS);
        UserAccount account = new UserAccount("usr-a", "a@example.com", "An", "hash", "#000000", "2026-12-10");
        account.setTimeZone("Europe/Paris");
        account.setTokenVersion(3);
        store.getUserRepository().save(account);
        UserAccount loaded = store.getUserRepository().findById("usr-a").orElseThrow();
        assertEquals(loaded.getTimeZone(), "Europe/Paris");
        assertEquals(loaded.getTokenVersion(), 3);

        ScheduleRepository schedule = store.createUserScheduleRepository("usr-a", true);
        CalendarItem item = new CalendarItem();
        item.setId("evt-1");
        item.setTitle("Họp nhóm");
        item.setCalendarId("cal-work");
        item.setStartDate("2026-12-11");
        item.setEndDate("2026-12-11");
        schedule.saveItem(item);
        String id = "evt-1";
        assertEquals(schedule.findItemById(id).orElseThrow().getTitle(), "Họp nhóm");
    }

    @Test(
            description =
                    "ARCH-09: database tạo bằng code trước Flyway được đánh mốc V1, rồi thêm cột mới, giữ dữ liệu cũ")
    public void legacyDatabaseIsBaselinedAndUpgraded() throws Exception {
        String db = newDatabase();
        execute(
                db,
                LEGACY_USERS_TABLE,
                LEGACY_CALENDARS_TABLE,
                LEGACY_ITEMS_TABLE,
                "INSERT INTO fp_users VALUES ('usr-old','old@example.com','Cũ','x','#000','2026-01-01',null,null)");

        JdbcDataStore store = open(db);

        assertEquals(appliedVersions(db), ALL_VERSIONS);
        UserAccount old = store.getUserRepository().findById("usr-old").orElseThrow();
        assertEquals(old.getTokenVersion(), 0);
        assertEquals(old.getTimeZone(), null);
    }

    @Test(
            description =
                    "ARCH-09: database đã có cột token_version / time_zone (tạo giữa SEC-07 và ARCH-09) vẫn nâng cấp được")
    public void databaseWithColumnsAlreadyAddedIsUpgraded() throws Exception {
        String db = newDatabase();
        execute(
                db,
                LEGACY_USERS_TABLE,
                LEGACY_CALENDARS_TABLE,
                LEGACY_ITEMS_TABLE,
                "ALTER TABLE fp_users ADD COLUMN token_version INT DEFAULT 0 NOT NULL",
                "ALTER TABLE fp_users ADD COLUMN time_zone VARCHAR(64)");

        open(db);

        assertEquals(appliedVersions(db), ALL_VERSIONS);
    }

    @Test(description = "ARCH-09: khởi động lần hai không chạy lại migration")
    public void secondStartIsNoOp() throws Exception {
        String db = newDatabase();
        open(db).close();
        open(db);
        assertEquals(appliedVersions(db), ALL_VERSIONS);
    }

    private static final String LEGACY_USERS_TABLE = """
            CREATE TABLE fp_users (id VARCHAR(64) PRIMARY KEY, email VARCHAR(190) UNIQUE NOT NULL,
            full_name VARCHAR(160) NOT NULL, password_hash VARCHAR(512) NOT NULL, avatar_color VARCHAR(32) NOT NULL,
            created_at VARCHAR(64) NOT NULL, personal_photo TEXT, photo_caption VARCHAR(160))""";
    private static final String LEGACY_CALENDARS_TABLE = """
            CREATE TABLE fp_calendars (user_id VARCHAR(64) NOT NULL, id VARCHAR(64) NOT NULL, sort_order INT NOT NULL,
            payload TEXT NOT NULL, PRIMARY KEY (user_id, id))""";
    private static final String LEGACY_ITEMS_TABLE = """
            CREATE TABLE fp_items (user_id VARCHAR(64) NOT NULL, id VARCHAR(64) NOT NULL, calendar_id VARCHAR(64) NOT NULL,
            start_date VARCHAR(16) NOT NULL, payload TEXT NOT NULL, PRIMARY KEY (user_id, id))""";
}
