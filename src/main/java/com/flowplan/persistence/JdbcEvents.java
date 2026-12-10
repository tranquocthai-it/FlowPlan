package com.flowplan.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.shared.error.ConflictException;
import com.flowplan.shared.json.JsonMapper;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Đọc / ghi sự kiện trên bảng quan hệ {@code fp_events} và {@code fp_event_occurrence_overrides} (ARCH-09, ADR 0005).
 * Mọi hàm nhận {@link Connection} của người gọi để chạy chung một transaction.
 */
final class JdbcEvents {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter LENIENT_TIME = DateTimeFormatter.ofPattern("H:mm[:ss]");
    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {};
    private static final TypeReference<List<Integer>> INTEGERS = new TypeReference<>() {};

    private static final String COLUMNS = "id, calendar_id, kind, title, color_override, all_day, start_date, end_date,"
            + " start_time, end_time, recurrence, recurrence_until, location, video_link, guests, reminders,"
            + " availability, visibility, description, completed, version";

    private static final String SET_COLUMNS = "calendar_id = ?, kind = ?, title = ?, color_override = ?, all_day = ?,"
            + " start_date = ?, end_date = ?, start_time = ?, end_time = ?, recurrence = ?, recurrence_until = ?,"
            + " location = ?, video_link = ?, guests = ?, reminders = ?, availability = ?, visibility = ?,"
            + " description = ?, completed = ?, version = version + 1";

    private static final int CONTENT_PARAMS = 19;

    private JdbcEvents() {}

    static List<CalendarItem> findAll(Connection conn, String userId) throws Exception {
        Map<String, CalendarItem> byId = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT " + COLUMNS + " FROM fp_events WHERE user_id = ? ORDER BY start_date ASC, id ASC")) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CalendarItem item = read(rs);
                    byId.put(item.getId(), item);
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT event_id, occurrence_date, override_type FROM fp_event_occurrence_overrides"
                        + " WHERE user_id = ? ORDER BY occurrence_date ASC")) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CalendarItem item = byId.get(rs.getString(1));
                    if (item != null) {
                        addOverride(item, rs.getObject(2, LocalDate.class), rs.getString(3));
                    }
                }
            }
        }
        return new ArrayList<>(byId.values());
    }

    static Optional<CalendarItem> findById(Connection conn, String userId, String id) throws Exception {
        CalendarItem item;
        try (PreparedStatement ps =
                conn.prepareStatement("SELECT " + COLUMNS + " FROM fp_events WHERE user_id = ? AND id = ?")) {
            ps.setString(1, userId);
            ps.setString(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                item = read(rs);
            }
        }
        try (PreparedStatement ps =
                conn.prepareStatement("SELECT occurrence_date, override_type FROM fp_event_occurrence_overrides"
                        + " WHERE user_id = ? AND event_id = ? ORDER BY occurrence_date ASC")) {
            ps.setString(1, userId);
            ps.setString(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    addOverride(item, rs.getObject(1, LocalDate.class), rs.getString(2));
                }
            }
        }
        return Optional.of(item);
    }

    /**
     * Ghi một sự kiện. Có {@code version}: chỉ cập nhật khi khớp bản đang lưu, lệch thì ném {@link ConflictException}.
     * Không có {@code version}: ghi đè (client cũ). Sự kiện mới bắt đầu ở version 0, mỗi lần lưu tăng 1.
     */
    static CalendarItem save(Connection conn, String userId, CalendarItem item) throws Exception {
        CalendarItem copy = item.copy();
        Integer expected = copy.getVersion();
        String sql = "UPDATE fp_events SET " + SET_COLUMNS + " WHERE user_id = ? AND id = ?"
                + (expected != null ? " AND version = ?" : "");
        int updated;
        try (PreparedStatement up = conn.prepareStatement(sql)) {
            bindContent(up, copy);
            up.setString(CONTENT_PARAMS + 1, userId);
            up.setString(CONTENT_PARAMS + 2, copy.getId());
            if (expected != null) {
                up.setInt(CONTENT_PARAMS + 3, expected);
            }
            updated = up.executeUpdate();
        }
        if (updated == 0) {
            Optional<Integer> current = currentVersion(conn, userId, copy.getId());
            if (current.isPresent()) {
                throw new ConflictException("Sự kiện \"" + copy.getTitle() + "\" vừa được sửa ở nơi khác (bản "
                        + current.get() + ", bạn đang sửa bản " + expected + "). Hãy tải lại rồi sửa tiếp.");
            }
            try (PreparedStatement ins = conn.prepareStatement("INSERT INTO fp_events (user_id, " + COLUMNS
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)")) {
                ins.setString(1, userId);
                ins.setString(2, copy.getId());
                bindContent(new ShiftedParams(ins, 2), copy);
                ins.executeUpdate();
            }
        }
        replaceOverrides(conn, userId, copy);
        copy.setVersion(currentVersion(conn, userId, copy.getId()).orElseThrow());
        return copy;
    }

    static boolean delete(Connection conn, String userId, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM fp_events WHERE user_id = ? AND id = ?")) {
            ps.setString(1, userId);
            ps.setString(2, id);
            return ps.executeUpdate() > 0;
        }
    }

    static void deleteByCalendar(Connection conn, String userId, String calendarId) throws SQLException {
        try (PreparedStatement ps =
                conn.prepareStatement("DELETE FROM fp_events WHERE user_id = ? AND calendar_id = ?")) {
            ps.setString(1, userId);
            ps.setString(2, calendarId);
            ps.executeUpdate();
        }
    }

    static void deleteAll(Connection conn, String userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM fp_events WHERE user_id = ?")) {
            ps.setString(1, userId);
            ps.executeUpdate();
        }
    }

    private static Optional<Integer> currentVersion(Connection conn, String userId, String id) throws SQLException {
        try (PreparedStatement ps =
                conn.prepareStatement("SELECT version FROM fp_events WHERE user_id = ? AND id = ?")) {
            ps.setString(1, userId);
            ps.setString(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
            }
        }
    }

    private static void replaceOverrides(Connection conn, String userId, CalendarItem item) throws SQLException {
        try (PreparedStatement del =
                conn.prepareStatement("DELETE FROM fp_event_occurrence_overrides WHERE user_id = ? AND event_id = ?")) {
            del.setString(1, userId);
            del.setString(2, item.getId());
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement("INSERT INTO fp_event_occurrence_overrides"
                + " (user_id, event_id, occurrence_date, override_type) VALUES (?, ?, ?, ?)")) {
            int rows = addOverrideRows(ins, userId, item.getId(), item.getCompletedDates(), "completed")
                    + addOverrideRows(ins, userId, item.getId(), item.getExcludedDates(), "excluded");
            if (rows > 0) {
                ins.executeBatch();
            }
        }
    }

    private static int addOverrideRows(
            PreparedStatement ps, String userId, String eventId, List<String> dates, String type) throws SQLException {
        Set<LocalDate> unique = new LinkedHashSet<>();
        for (String d : dates) {
            LocalDate day = parseDate(d);
            if (day == null) {
                throw new IllegalArgumentException("Ngày không hợp lệ trong danh sách " + type + ": " + d);
            }
            unique.add(day);
        }
        for (LocalDate day : unique) {
            ps.setString(1, userId);
            ps.setString(2, eventId);
            ps.setDate(3, Date.valueOf(day));
            ps.setString(4, type);
            ps.addBatch();
        }
        return unique.size();
    }

    private static void addOverride(CalendarItem item, LocalDate day, String type) {
        if ("completed".equals(type)) {
            item.getCompletedDates().add(day.toString());
        } else if ("excluded".equals(type)) {
            item.getExcludedDates().add(day.toString());
        }
    }

    private static CalendarItem read(ResultSet rs) throws Exception {
        CalendarItem item = new CalendarItem();
        item.setId(rs.getString("id"));
        item.setCalendarId(rs.getString("calendar_id"));
        item.setKind(rs.getString("kind"));
        item.setTitle(rs.getString("title"));
        item.setColorOverride(rs.getString("color_override"));
        item.setAllDay(rs.getBoolean("all_day"));
        item.setStartDate(rs.getObject("start_date", LocalDate.class).toString());
        item.setEndDate(rs.getObject("end_date", LocalDate.class).toString());
        item.setStartTime(rs.getObject("start_time", LocalTime.class).format(HH_MM));
        item.setEndTime(rs.getObject("end_time", LocalTime.class).format(HH_MM));
        item.setRecurrence(rs.getString("recurrence"));
        LocalDate until = rs.getObject("recurrence_until", LocalDate.class);
        item.setRecurrenceUntil(until == null ? null : until.toString());
        item.setLocation(rs.getString("location"));
        item.setVideoLink(rs.getString("video_link"));
        item.setGuests(new ArrayList<>(readList(rs.getString("guests"), STRINGS)));
        item.setReminders(new ArrayList<>(readList(rs.getString("reminders"), INTEGERS)));
        item.setAvailability(rs.getString("availability"));
        item.setVisibility(rs.getString("visibility"));
        item.setDescription(rs.getString("description"));
        item.setCompleted(rs.getBoolean("completed"));
        item.setCompletedDates(new ArrayList<>());
        item.setExcludedDates(new ArrayList<>());
        item.setVersion(rs.getInt("version"));
        return item;
    }

    private static <T> List<T> readList(String json, TypeReference<List<T>> type) throws Exception {
        return json == null || json.isBlank() ? List.of() : JsonMapper.get().readValue(json, type);
    }

    /** Gán 19 tham số nội dung (cùng thứ tự với {@link #SET_COLUMNS}) bắt đầu từ vị trí 1. */
    private static void bindContent(Params p, CalendarItem it) throws Exception {
        LocalDate start = parseDate(it.getStartDate());
        if (start == null) {
            throw new IllegalArgumentException("Ngày bắt đầu không hợp lệ: " + it.getStartDate());
        }
        LocalDate end = parseDate(it.getEndDate());
        LocalDate until = parseDate(it.getRecurrenceUntil());
        int i = 1;
        p.setString(i++, it.getCalendarId());
        p.setString(i++, it.getKind());
        p.setString(i++, it.getTitle());
        p.setString(i++, it.getColorOverride());
        p.setBoolean(i++, it.isAllDay());
        p.setDate(i++, Date.valueOf(start));
        p.setDate(i++, Date.valueOf(end != null ? end : start));
        p.setTime(i++, Time.valueOf(parseTime(it.getStartTime(), LocalTime.of(9, 0))));
        p.setTime(i++, Time.valueOf(parseTime(it.getEndTime(), LocalTime.of(10, 0))));
        p.setString(i++, it.getRecurrence() == null ? "none" : it.getRecurrence());
        p.setDate(i++, until == null ? null : Date.valueOf(until));
        p.setString(i++, it.getLocation());
        p.setString(i++, it.getVideoLink());
        p.setString(i++, JsonMapper.get().writeValueAsString(it.getGuests()));
        p.setString(i++, JsonMapper.get().writeValueAsString(it.getReminders()));
        p.setString(i++, it.getAvailability());
        p.setString(i++, it.getVisibility());
        p.setString(i++, it.getDescription());
        p.setBoolean(i, it.isCompleted());
    }

    private static void bindContent(PreparedStatement ps, CalendarItem it) throws Exception {
        bindContent(new ShiftedParams(ps, 0), it);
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

    private static LocalTime parseTime(String value, LocalTime fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return LocalTime.parse(value.trim(), LENIENT_TIME);
        } catch (DateTimeParseException ex) {
            return fallback;
        }
    }

    private interface Params {
        void setString(int i, String v) throws SQLException;

        void setBoolean(int i, boolean v) throws SQLException;

        void setDate(int i, Date v) throws SQLException;

        void setTime(int i, Time v) throws SQLException;
    }

    /** Gán tham số lệch {@code offset} vị trí, để dùng chung thứ tự cột cho UPDATE và INSERT. */
    private record ShiftedParams(PreparedStatement ps, int offset) implements Params {
        @Override
        public void setString(int i, String v) throws SQLException {
            ps.setString(offset + i, v);
        }

        @Override
        public void setBoolean(int i, boolean v) throws SQLException {
            ps.setBoolean(offset + i, v);
        }

        @Override
        public void setDate(int i, Date v) throws SQLException {
            ps.setDate(offset + i, v);
        }

        @Override
        public void setTime(int i, Time v) throws SQLException {
            ps.setTime(offset + i, v);
        }
    }
}
