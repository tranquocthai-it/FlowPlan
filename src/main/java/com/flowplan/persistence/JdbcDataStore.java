package com.flowplan.persistence;

import com.flowplan.auth.domain.UserAccount;
import com.flowplan.auth.domain.UserRepository;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.domain.ScheduleRepository;
import com.flowplan.schedule.domain.UserCalendar;
import com.flowplan.schedule.infrastructure.JsonFileScheduleRepository;
import com.flowplan.shared.error.ConflictException;
import com.flowplan.shared.json.JsonMapper;
import com.flowplan.shared.time.UserTime;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.Closeable;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;

public class JdbcDataStore implements Closeable {

    private final HikariDataSource dataSource;
    private final String dialect;
    private final UserRepository userRepository;
    private final UserTime userTime;

    public JdbcDataStore(String rawUrl, String envUser, String envPassword, UserTime userTime) {
        this.userTime = userTime;
        ParsedDbConfig parsed = parseDatabaseUrl(rawUrl, envUser, envPassword);
        this.dialect = parsed.dialect;

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(parsed.jdbcUrl);
        if (parsed.username != null && !parsed.username.isBlank()) {
            cfg.setUsername(parsed.username);
        }
        if (parsed.password != null) {
            cfg.setPassword(parsed.password);
        }
        if ("postgresql".equals(parsed.dialect)) {
            cfg.setDriverClassName("org.postgresql.Driver");
        } else if ("mysql".equals(parsed.dialect)) {
            cfg.setDriverClassName("com.mysql.cj.jdbc.Driver");
        }
        cfg.setMaximumPoolSize(5);
        cfg.setMinimumIdle(0);
        cfg.setIdleTimeout(60_000);
        cfg.setConnectionTimeout(20_000);
        cfg.setPoolName("FlowPlanPool");

        this.dataSource = new HikariDataSource(cfg);
        initSchema();
        this.userRepository = new JdbcUserRepository();
    }

    public String getDialect() {
        return dialect;
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    public ScheduleRepository createUserScheduleRepository(String userId, boolean freshWorkspace) {
        return new JdbcScheduleRepository(userId, freshWorkspace);
    }

    @Override
    public void close() {
        dataSource.close();
    }

    /**
     * Tạo / nâng cấp schema bằng Flyway (ARCH-09, ADR 0005): SQL trong {@code db/migration}, migration Java trong
     * {@code com.flowplan.persistence.migration}. Database tạo trước Flyway (đã có bảng, chưa có lịch sử) được đánh mốc
     * phiên bản 1 rồi chạy các bản sau.
     */
    private void initSchema() {
        try {
            Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration", "classpath:com/flowplan/persistence/migration")
                    .baselineOnMigrate(true)
                    .baselineVersion("1")
                    .load()
                    .migrate();
        } catch (FlywayException ex) {
            throw new IllegalStateException("Không thể nâng cấp schema database: " + ex.getMessage(), ex);
        }
    }

    private static class ParsedDbConfig {
        final String jdbcUrl;
        final String username;
        final String password;
        final String dialect;

        ParsedDbConfig(String jdbcUrl, String username, String password, String dialect) {
            this.jdbcUrl = jdbcUrl;
            this.username = username;
            this.password = password;
            this.dialect = dialect;
        }
    }

    static ParsedDbConfig parseDatabaseUrl(String rawUrl, String envUser, String envPassword) {
        String trimmed = rawUrl.trim();
        if (trimmed.startsWith("jdbc:")) {
            String lower = trimmed.toLowerCase(Locale.ROOT);
            String dialect = lower.startsWith("jdbc:mysql:") ? "mysql" : "postgresql";
            return new ParsedDbConfig(trimmed, envUser, envPassword, dialect);
        }

        URI uri = URI.create(trimmed);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String dialect = "mysql".equals(scheme) ? "mysql" : "postgresql";
        String jdbcPrefix = "mysql".equals(dialect) ? "jdbc:mysql://" : "jdbc:postgresql://";

        String user = envUser;
        String pass = envPassword;
        String rawUserInfo = uri.getRawUserInfo();
        if (rawUserInfo != null && !rawUserInfo.isEmpty()) {
            int colon = rawUserInfo.indexOf(':');
            if (colon >= 0) {
                user = URLDecoder.decode(rawUserInfo.substring(0, colon), StandardCharsets.UTF_8);
                pass = URLDecoder.decode(rawUserInfo.substring(colon + 1), StandardCharsets.UTF_8);
            } else {
                user = URLDecoder.decode(rawUserInfo, StandardCharsets.UTF_8);
            }
        }

        StringBuilder sb = new StringBuilder(jdbcPrefix).append(uri.getHost());
        if (uri.getPort() > 0) {
            sb.append(':').append(uri.getPort());
        }
        sb.append(uri.getRawPath() != null ? uri.getRawPath() : "");
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            sb.append('?').append(uri.getRawQuery());
        }
        return new ParsedDbConfig(sb.toString(), user, pass, dialect);
    }

    private class JdbcUserRepository implements UserRepository {

        @Override
        public Optional<UserAccount> findById(String id) {
            if (id == null || id.isBlank()) {
                return Optional.empty();
            }
            String sql =
                    "SELECT id, email, full_name, password_hash, avatar_color, created_at, personal_photo, photo_caption, token_version, time_zone FROM fp_users WHERE id = ?";
            try (Connection conn = dataSource.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapUser(rs));
                    }
                }
                return Optional.empty();
            } catch (SQLException ex) {
                throw new IllegalStateException("Lỗi truy vấn tài khoản theo ID: " + ex.getMessage(), ex);
            }
        }

        @Override
        public Optional<UserAccount> findByEmail(String normalizedEmail) {
            if (normalizedEmail == null || normalizedEmail.isBlank()) {
                return Optional.empty();
            }
            String sql =
                    "SELECT id, email, full_name, password_hash, avatar_color, created_at, personal_photo, photo_caption, token_version, time_zone FROM fp_users WHERE LOWER(email) = ?";
            try (Connection conn = dataSource.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, normalizedEmail.trim().toLowerCase(Locale.ROOT));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapUser(rs));
                    }
                }
                return Optional.empty();
            } catch (SQLException ex) {
                throw new IllegalStateException("Lỗi truy vấn tài khoản theo email: " + ex.getMessage(), ex);
            }
        }

        @Override
        public UserAccount save(UserAccount user) {
            String updateSql = """
                    UPDATE fp_users
                    SET email = ?, full_name = ?, password_hash = ?, avatar_color = ?, created_at = ?, personal_photo = ?, photo_caption = ?, token_version = ?, time_zone = ?
                    WHERE id = ?
                    """;
            String insertSql = """
                    INSERT INTO fp_users (id, email, full_name, password_hash, avatar_color, created_at, personal_photo, photo_caption, token_version, time_zone)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (Connection conn = dataSource.getConnection()) {
                try (PreparedStatement up = conn.prepareStatement(updateSql)) {
                    up.setString(1, user.getEmail());
                    up.setString(2, user.getFullName());
                    up.setString(3, user.getPasswordHash());
                    up.setString(4, user.getAvatarColor());
                    up.setString(5, user.getCreatedAt());
                    up.setString(6, user.getPersonalPhoto());
                    up.setString(7, user.getPhotoCaption());
                    up.setInt(8, user.getTokenVersion());
                    up.setString(9, user.getTimeZone());
                    up.setString(10, user.getId());
                    if (up.executeUpdate() > 0) {
                        return user.copy();
                    }
                }
                try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                    ins.setString(1, user.getId());
                    ins.setString(2, user.getEmail());
                    ins.setString(3, user.getFullName());
                    ins.setString(4, user.getPasswordHash());
                    ins.setString(5, user.getAvatarColor());
                    ins.setString(6, user.getCreatedAt());
                    ins.setString(7, user.getPersonalPhoto());
                    ins.setString(8, user.getPhotoCaption());
                    ins.setInt(9, user.getTokenVersion());
                    ins.setString(10, user.getTimeZone());
                    ins.executeUpdate();
                }
                return user.copy();
            } catch (SQLException ex) {
                throw new IllegalStateException("Lỗi lưu tài khoản người dùng: " + ex.getMessage(), ex);
            }
        }

        private UserAccount mapUser(ResultSet rs) throws SQLException {
            UserAccount acc = new UserAccount(
                    rs.getString("id"),
                    rs.getString("email"),
                    rs.getString("full_name"),
                    rs.getString("password_hash"),
                    rs.getString("avatar_color"),
                    rs.getString("created_at"));
            acc.setPersonalPhoto(rs.getString("personal_photo"));
            acc.setPhotoCaption(rs.getString("photo_caption"));
            acc.setTokenVersion(rs.getInt("token_version"));
            acc.setTimeZone(rs.getString("time_zone"));
            return acc;
        }
    }

    private class JdbcScheduleRepository implements ScheduleRepository {

        private final String userId;

        JdbcScheduleRepository(String userId, boolean freshWorkspace) {
            this.userId = userId;
            ensureInitialized(freshWorkspace);
        }

        private void ensureInitialized(boolean freshWorkspace) {
            String sql = "SELECT COUNT(*) FROM fp_calendars WHERE user_id = ?";
            try (Connection conn = dataSource.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return;
                    }
                }
            } catch (SQLException ex) {
                throw new IllegalStateException("Lỗi kiểm tra kho lịch người dùng: " + ex.getMessage(), ex);
            }
            if (freshWorkspace) {
                seedFreshUserWorkspace(userTime.today().toString());
            } else {
                resetToDefaultData();
            }
        }

        @Override
        public List<CalendarItem> findAllItems() {
            return inTransaction("đọc danh sách sự kiện", conn -> JdbcEvents.findAll(conn, userId));
        }

        @Override
        public Optional<CalendarItem> findItemById(String id) {
            return inTransaction("đọc chi tiết sự kiện", conn -> JdbcEvents.findById(conn, userId, id));
        }

        @Override
        public CalendarItem saveItem(CalendarItem item) {
            return inTransaction("lưu sự kiện", conn -> JdbcEvents.save(conn, userId, item));
        }

        @Override
        public List<CalendarItem> saveItems(List<CalendarItem> items) {
            return inTransaction("lưu nhiều sự kiện", conn -> {
                List<CalendarItem> saved = new ArrayList<>();
                for (CalendarItem item : items) {
                    saved.add(JdbcEvents.save(conn, userId, item));
                }
                return saved;
            });
        }

        @Override
        public boolean deleteItem(String id) {
            return inTransaction("xóa sự kiện", conn -> JdbcEvents.delete(conn, userId, id));
        }

        @Override
        public List<UserCalendar> findAllCalendars() {
            String sql = "SELECT payload FROM fp_calendars WHERE user_id = ? ORDER BY sort_order ASC, id ASC";
            List<UserCalendar> list = new ArrayList<>();
            try (Connection conn = dataSource.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(JsonMapper.get().readValue(rs.getString(1), UserCalendar.class));
                    }
                }
                return list;
            } catch (Exception ex) {
                throw new IllegalStateException("Lỗi đọc bộ lịch từ DB: " + ex.getMessage(), ex);
            }
        }

        @Override
        public Optional<UserCalendar> findCalendarById(String id) {
            String sql = "SELECT payload FROM fp_calendars WHERE user_id = ? AND id = ?";
            try (Connection conn = dataSource.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, userId);
                ps.setString(2, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(JsonMapper.get().readValue(rs.getString(1), UserCalendar.class));
                    }
                }
                return Optional.empty();
            } catch (Exception ex) {
                throw new IllegalStateException("Lỗi đọc chi tiết bộ lịch từ DB: " + ex.getMessage(), ex);
            }
        }

        @Override
        public UserCalendar saveCalendar(UserCalendar calendar) {
            UserCalendar copy = calendar.copy();
            try (Connection conn = dataSource.getConnection()) {
                String json = JsonMapper.get().writeValueAsString(copy);
                try (PreparedStatement up =
                        conn.prepareStatement("UPDATE fp_calendars SET payload = ? WHERE user_id = ? AND id = ?")) {
                    up.setString(1, json);
                    up.setString(2, userId);
                    up.setString(3, copy.getId());
                    if (up.executeUpdate() > 0) {
                        return copy;
                    }
                }
                int nextOrder = findAllCalendars().size();
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO fp_calendars (user_id, id, sort_order, payload) VALUES (?, ?, ?, ?)")) {
                    ins.setString(1, userId);
                    ins.setString(2, copy.getId());
                    ins.setInt(3, nextOrder);
                    ins.setString(4, json);
                    ins.executeUpdate();
                }
                return copy;
            } catch (Exception ex) {
                throw new IllegalStateException("Lỗi lưu bộ lịch vào DB: " + ex.getMessage(), ex);
            }
        }

        @Override
        public boolean deleteCalendar(String id) {
            try (Connection conn = dataSource.getConnection();
                    PreparedStatement ps =
                            conn.prepareStatement("DELETE FROM fp_calendars WHERE user_id = ? AND id = ?")) {
                ps.setString(1, userId);
                ps.setString(2, id);
                return ps.executeUpdate() > 0;
            } catch (SQLException ex) {
                throw new IllegalStateException("Lỗi xóa bộ lịch khỏi DB: " + ex.getMessage(), ex);
            }
        }

        @Override
        public void deleteItemsByCalendarId(String calendarId) {
            inTransaction("xóa sự kiện theo bộ lịch", conn -> {
                JdbcEvents.deleteByCalendar(conn, userId, calendarId);
                return null;
            });
        }

        @Override
        public boolean deleteCalendarWithItems(String calendarId) {
            return inTransaction("xóa bộ lịch", conn -> {
                JdbcEvents.deleteByCalendar(conn, userId, calendarId);
                try (PreparedStatement ps =
                        conn.prepareStatement("DELETE FROM fp_calendars WHERE user_id = ? AND id = ?")) {
                    ps.setString(1, userId);
                    ps.setString(2, calendarId);
                    if (ps.executeUpdate() == 0) {
                        conn.rollback();
                        return false;
                    }
                }
                return true;
            });
        }

        @Override
        public void resetToDefaultData() {
            resetToDefaultData(JsonFileScheduleRepository.DEFAULT_TODAY);
        }

        @Override
        public void resetToDefaultData(String baseDate) {
            String anchor =
                    (baseDate == null || baseDate.isBlank()) ? JsonFileScheduleRepository.DEFAULT_TODAY : baseDate;
            replaceAllForUser(
                    JsonFileScheduleRepository.createDefaultCalendars(),
                    JsonFileScheduleRepository.createDefaultItems(anchor));
        }

        @Override
        public void seedFreshUserWorkspace(String baseDate) {
            String anchor =
                    (baseDate == null || baseDate.isBlank()) ? userTime.today().toString() : baseDate;
            replaceAllForUser(
                    JsonFileScheduleRepository.createDefaultCalendars(),
                    JsonFileScheduleRepository.createWelcomeItems(anchor));
        }

        private void replaceAllForUser(List<UserCalendar> cals, List<CalendarItem> seedItems) {
            inTransaction("khởi tạo dữ liệu người dùng", conn -> {
                JdbcEvents.deleteAll(conn, userId);
                try (PreparedStatement delCals = conn.prepareStatement("DELETE FROM fp_calendars WHERE user_id = ?")) {
                    delCals.setString(1, userId);
                    delCals.executeUpdate();
                }
                try (PreparedStatement insCal = conn.prepareStatement(
                        "INSERT INTO fp_calendars (user_id, id, sort_order, payload) VALUES (?, ?, ?, ?)")) {
                    for (int i = 0; i < cals.size(); i++) {
                        UserCalendar c = cals.get(i);
                        insCal.setString(1, userId);
                        insCal.setString(2, c.getId());
                        insCal.setInt(3, i);
                        insCal.setString(4, JsonMapper.get().writeValueAsString(c));
                        insCal.addBatch();
                    }
                    insCal.executeBatch();
                }
                for (CalendarItem it : seedItems) {
                    JdbcEvents.save(conn, userId, it);
                }
                return null;
            });
        }

        /**
         * Chạy {@code work} trong một transaction (ARCH-09): lỗi thì hoàn tác toàn bộ. {@link ConflictException} và
         * lỗi dữ liệu đầu vào được ném nguyên vẹn để API trả 409 / 400; lỗi khác bọc thành
         * {@link IllegalStateException}.
         */
        private <T> T inTransaction(String action, SqlWork<T> work) {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    T result = work.run(conn);
                    conn.commit();
                    return result;
                } catch (Exception ex) {
                    conn.rollback();
                    throw ex;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (ConflictException | IllegalArgumentException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IllegalStateException("Lỗi " + action + " trong DB: " + ex.getMessage(), ex);
            }
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection conn) throws Exception;
    }
}
