package com.flowplan.schedule.web;

import com.flowplan.schedule.application.ScheduleService;
import com.flowplan.schedule.domain.UserCalendar;
import com.flowplan.shared.http.BaseJsonServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

/**
 * REST Servlet quản lý danh sách "Bộ lịch của tôi" (/api/calendars/*).
 */
public class CalendarServlet extends BaseJsonServlet {

    private final WorkspaceResolver workspaces;

    public CalendarServlet(WorkspaceResolver workspaces) {
        this.workspaces = workspaces;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            writeJson(resp, HttpServletResponse.SC_OK, svc.listCalendars());
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length == 0) {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = readBody(req, Map.class);
                UserCalendar created = svc.createCalendar(payload.get("name"), payload.get("color"));
                writeJson(resp, HttpServletResponse.SC_CREATED, created);
                return;
            }
            if (segments.length == 2 && "toggle".equals(segments[1])) {
                UserCalendar updated = svc.toggleCalendarVisibility(segments[0]);
                writeJson(resp, HttpServletResponse.SC_OK, updated);
                return;
            }
            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API bộ lịch không tồn tại.");
        });
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length == 2 && "color".equals(segments[1])) {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = readBody(req, Map.class);
                UserCalendar updated = svc.updateCalendarColor(segments[0], payload.get("color"));
                writeJson(resp, HttpServletResponse.SC_OK, updated);
                return;
            }
            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API bộ lịch không tồn tại.");
        });
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(req, resp, HttpServletResponse.SC_BAD_REQUEST, null, "Thiếu mã bộ lịch cần xóa.");
                return;
            }
            svc.deleteCalendar(segments[0]);
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
        });
    }
}
