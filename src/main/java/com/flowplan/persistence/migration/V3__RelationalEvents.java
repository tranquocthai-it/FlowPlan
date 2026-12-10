package com.flowplan.persistence.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Set;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ARCH-09 phần 2 (ADR 0005): sự kiện chuyển từ cột {@code payload} (JSON dạng chuỗi) của {@code fp_items} sang bảng
 * {@code fp_events} có cột thật (ngày kiểu {@code DATE}, giờ kiểu {@code TIME}, {@code version} cho khóa lạc quan).
 * Ngày đã hoàn thành và ngày tách khỏi chuỗi lặp nằm ở {@code fp_event_occurrence_overrides}.
 *
 * <p>Bảng {@code fp_items} được giữ nguyên một bản phát hành để có đường lùi, rồi xóa ở migration sau. Migration đọc
 * JSON bằng {@link JsonNode}, không dùng lớp domain, để không đổi nghĩa khi domain thay đổi về sau. Viết SQL chung chạy
 * được trên PostgreSQL lẫn MySQL.
 */
public class V3__RelationalEvents extends BaseJavaMigration {

    private static final Logger LOG = LoggerFactory.getLogger(V3__RelationalEvents.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter LENIENT_TIME = DateTimeFormatter.ofPattern("H:mm[:ss]");

    static final String CREATE_EVENTS = """
            CREATE TABLE fp_events (
                user_id VARCHAR(64) NOT NULL,
                id VARCHAR(64) NOT NULL,
                calendar_id VARCHAR(64) NOT NULL,
                kind VARCHAR(16) NOT NULL,
                title TEXT NOT NULL,
                color_override VARCHAR(32),
                all_day BOOLEAN NOT NULL,
                start_date DATE NOT NULL,
                end_date DATE NOT NULL,
                start_time TIME NOT NULL,
                end_time TIME NOT NULL,
                recurrence VARCHAR(16) NOT NULL,
                recurrence_until DATE,
                location TEXT,
                video_link TEXT,
                guests TEXT,
                reminders TEXT,
                availability VARCHAR(32) NOT NULL,
                visibility VARCHAR(32) NOT NULL,
                description TEXT,
                completed BOOLEAN NOT NULL,
                version INT DEFAULT 0 NOT NULL,
                PRIMARY KEY (user_id, id)
            )""";

    static final String CREATE_OVERRIDES = """
            CREATE TABLE fp_event_occurrence_overrides (
                user_id VARCHAR(64) NOT NULL,
                event_id VARCHAR(64) NOT NULL,
                occurrence_date DATE NOT NULL,
                override_type VARCHAR(16) NOT NULL,
                PRIMARY KEY (user_id, event_id, occurrence_date, override_type),
                FOREIGN KEY (user_id, event_id) REFERENCES fp_events (user_id, id) ON DELETE CASCADE
            )""";

    static final String INSERT_EVENT = """
            INSERT INTO fp_events (user_id, id, calendar_id, kind, title, color_override, all_day, start_date,
                end_date, start_time, end_time, recurrence, recurrence_until, location, video_link, guests, reminders,
                availability, visibility, description, completed, version)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)""";

    static final String INSERT_OVERRIDE =
            "INSERT INTO fp_event_occurrence_overrides (user_id, event_id, occurrence_date, override_type) VALUES (?, ?, ?, ?)";

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        try (Statement st = conn.createStatement()) {
            st.executeUpdate(CREATE_EVENTS);
            st.executeUpdate(CREATE_OVERRIDES);
            st.executeUpdate("CREATE INDEX idx_fp_events_user_start ON fp_events (user_id, start_date)");
        }
        int copied = 0;
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT user_id, id, calendar_id, payload FROM fp_items");
                PreparedStatement insEvent = conn.prepareStatement(INSERT_EVENT);
                PreparedStatement insOverride = conn.prepareStatement(INSERT_OVERRIDE)) {
            while (rs.next()) {
                copyRow(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), insEvent, insOverride);
                copied++;
            }
        }
        LOG.info("ARCH-09: đã chuyển {} sự kiện từ fp_items sang fp_events", copied);
    }

    private static void copyRow(
            String userId,
            String id,
            String calendarId,
            String payload,
            PreparedStatement insEvent,
            PreparedStatement insOverride)
            throws SQLException {
        JsonNode n;
        try {
            n = JSON.readTree(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("payload hỏng ở fp_items (" + userId + ", " + id + ")", ex);
        }
        LocalDate start = requiredDate(n, "startDate", userId, id);
        LocalDate end = optionalDate(n, "endDate");
        int i = 1;
        insEvent.setString(i++, userId);
        insEvent.setString(i++, id);
        insEvent.setString(i++, text(n, "calendarId", calendarId));
        insEvent.setString(i++, text(n, "kind", "event"));
        insEvent.setString(i++, text(n, "title", ""));
        insEvent.setString(i++, text(n, "colorOverride", null));
        insEvent.setBoolean(i++, n.path("allDay").asBoolean(false));
        insEvent.setDate(i++, Date.valueOf(start));
        insEvent.setDate(i++, Date.valueOf(end != null ? end : start));
        insEvent.setTime(i++, Time.valueOf(time(n, "startTime", LocalTime.of(9, 0))));
        insEvent.setTime(i++, Time.valueOf(time(n, "endTime", LocalTime.of(10, 0))));
        insEvent.setString(i++, text(n, "recurrence", "none"));
        LocalDate until = optionalDate(n, "recurrenceUntil");
        insEvent.setDate(i++, until != null ? Date.valueOf(until) : null);
        insEvent.setString(i++, text(n, "location", ""));
        insEvent.setString(i++, text(n, "videoLink", ""));
        insEvent.setString(i++, array(n, "guests"));
        insEvent.setString(i++, array(n, "reminders"));
        insEvent.setString(i++, text(n, "availability", "busy"));
        insEvent.setString(i++, text(n, "visibility", "default"));
        insEvent.setString(i++, text(n, "description", ""));
        insEvent.setBoolean(i, n.path("completed").asBoolean(false));
        insEvent.executeUpdate();

        insertOverrides(insOverride, userId, id, n.path("completedDates"), "completed");
        insertOverrides(insOverride, userId, id, n.path("excludedDates"), "excluded");
    }

    private static void insertOverrides(PreparedStatement ps, String userId, String id, JsonNode dates, String type)
            throws SQLException {
        Set<LocalDate> seen = new HashSet<>();
        for (JsonNode d : dates) {
            LocalDate day = parseDate(d.asText(null));
            if (day == null || !seen.add(day)) {
                continue;
            }
            ps.setString(1, userId);
            ps.setString(2, id);
            ps.setDate(3, Date.valueOf(day));
            ps.setString(4, type);
            ps.executeUpdate();
        }
    }

    private static String text(JsonNode n, String field, String fallback) {
        JsonNode v = n.get(field);
        return v == null || v.isNull() ? fallback : v.asText();
    }

    private static String array(JsonNode n, String field) {
        JsonNode v = n.get(field);
        return v != null && v.isArray() ? v.toString() : "[]";
    }

    private static LocalDate requiredDate(JsonNode n, String field, String userId, String id) {
        LocalDate d = optionalDate(n, field);
        if (d == null) {
            throw new IllegalStateException(
                    "Sự kiện (" + userId + ", " + id + ") thiếu hoặc sai " + field + ": không chuyển được");
        }
        return d;
    }

    private static LocalDate optionalDate(JsonNode n, String field) {
        return parseDate(text(n, field, null));
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static LocalTime time(JsonNode n, String field, LocalTime fallback) {
        String value = text(n, field, null);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return LocalTime.parse(value.trim(), LENIENT_TIME);
        } catch (DateTimeParseException ex) {
            return fallback;
        }
    }
}
