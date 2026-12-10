package com.flowplan.schedule.web;

import com.flowplan.schedule.application.ScheduleService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.shared.http.BaseJsonServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

/**
 * REST Servlet quản lý toàn bộ Sự kiện & Việc cần làm (/api/events/*).
 * Hỗ trợ CRUD, nhân bản, đánh dấu hoàn thành theo ngày, kéo dời/giãn và reset dữ liệu mẫu.
 */
public class EventServlet extends BaseJsonServlet {

    private final WorkspaceResolver workspaces;

    public EventServlet(WorkspaceResolver workspaces) {
        this.workspaces = workspaces;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length == 0) {
                String query = req.getParameter("q");
                writeJson(resp, HttpServletResponse.SC_OK, svc.listItems(query));
                return;
            }
            if (segments.length == 1) {
                writeJson(resp, HttpServletResponse.SC_OK, svc.getItemOrThrow(segments[0]));
                return;
            }
            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);

            if (segments.length == 0) {
                CalendarItem body = readBody(req, CalendarItem.class);
                CalendarItem created = svc.createItem(body);
                writeJson(resp, HttpServletResponse.SC_CREATED, created);
                return;
            }

            if (segments.length == 1 && "reset".equals(segments[0])) {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = req.getContentLength() > 0 ? readBody(req, Map.class) : Map.of();
                String baseDate = payload.getOrDefault("baseDate", req.getParameter("baseDate"));
                if (baseDate != null && !baseDate.isBlank()) {
                    svc.resetDemoData(baseDate);
                } else {
                    svc.resetDemoData();
                }
                writeJson(resp, HttpServletResponse.SC_OK, Map.of("status", "reset_ok"));
                return;
            }

            if (segments.length == 2) {
                String id = segments[0];
                String action = segments[1];
                if ("duplicate".equals(action)) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> payload = req.getContentLength() > 0 ? readBody(req, Map.class) : Map.of();
                    CalendarItem cloned =
                            svc.duplicateItem(id, payload.get("occurrenceStartDate"), payload.get("occurrenceEndDate"));
                    writeJson(resp, HttpServletResponse.SC_CREATED, cloned);
                    return;
                }
                if ("toggle-complete".equals(action)) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> payload = req.getContentLength() > 0 ? readBody(req, Map.class) : Map.of();
                    CalendarItem updated = svc.toggleTaskComplete(id, payload.get("occurrenceDate"));
                    writeJson(resp, HttpServletResponse.SC_OK, updated);
                    return;
                }
                if ("move".equals(action)) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> payload = readBody(req, Map.class);
                    CalendarItem moved = svc.moveOrResizeItem(
                            id,
                            payload.get("originDate"),
                            payload.get("startDate"),
                            payload.get("startTime"),
                            payload.get("endTime"));
                    writeJson(resp, HttpServletResponse.SC_OK, moved);
                    return;
                }
            }

            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
        });
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(req, resp, HttpServletResponse.SC_BAD_REQUEST, null, "Thiếu mã sự kiện cần cập nhật.");
                return;
            }
            CalendarItem body = readBody(req, CalendarItem.class);
            CalendarItem updated = svc.updateItem(segments[0], body);
            writeJson(resp, HttpServletResponse.SC_OK, updated);
        });
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(req, resp, HttpServletResponse.SC_BAD_REQUEST, null, "Thiếu mã sự kiện cần xóa.");
                return;
            }
            svc.deleteItem(segments[0]);
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
        });
    }
}
