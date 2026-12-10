package com.flowplan.assistant.web;

import com.flowplan.assistant.application.SmartSchedulerService;
import com.flowplan.assistant.domain.FreeSlot;
import com.flowplan.assistant.domain.ParsedSchedule;
import com.flowplan.assistant.domain.WeeklyTimeDna;
import com.flowplan.schedule.application.ScheduleService;
import com.flowplan.schedule.domain.CalendarItem;
import com.flowplan.schedule.web.WorkspaceResolver;
import com.flowplan.shared.http.BaseJsonServlet;
import com.flowplan.shared.http.CurrentUser;
import com.flowplan.shared.time.UserTime;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * REST Servlet cho Trợ lý Lịch trình Thông minh (/api/schedule/*):
 * - POST /api/schedule/parse         : Phân tích câu lệnh Gõ nhanh tiếng Việt + kiểm tra trùng giờ
 * - GET  /api/schedule/insights      : Thống kê Time DNA tuần & Radar xung đột
 * - GET  /api/schedule/free-slots    : Gợi ý khe rảnh tự động theo thời lượng & buổi
 * - POST /api/schedule/resolve-conflict : Tự dời lịch 1 chạm gỡ xung đột
 */
public class SmartScheduleServlet extends BaseJsonServlet {

    private final WorkspaceResolver workspaces;
    private final SmartSchedulerService smartScheduler;
    private final UserTime userTime;

    public SmartScheduleServlet(WorkspaceResolver workspaces, SmartSchedulerService smartScheduler, UserTime userTime) {
        this.workspaces = workspaces;
        this.smartScheduler = smartScheduler;
        this.userTime = userTime;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            ScheduleService svc = workspaces.resolve(req);
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
                return;
            }
            String date = req.getParameter("date");
            if (date == null || date.isBlank()) {
                date = CurrentUser.today(req, userTime).toString();
            }

            if ("insights".equals(segments[0])) {
                WeeklyTimeDna dna = smartScheduler.analyzeWeeklyTimeDna(svc.listItems(null), svc.listCalendars(), date);
                writeJson(resp, HttpServletResponse.SC_OK, dna);
                return;
            }

            if ("free-slots".equals(segments[0])) {
                int duration = 60;
                String rawDur = req.getParameter("duration");
                if (rawDur != null && !rawDur.isBlank()) {
                    duration = Integer.parseInt(rawDur);
                }
                String period = req.getParameter("period");
                if (period == null || period.isBlank()) {
                    period = "all";
                }
                List<FreeSlot> slots = smartScheduler.findBestFreeSlots(
                        svc.listItems(null), svc.listCalendars(), date, duration, period);
                writeJson(resp, HttpServletResponse.SC_OK, slots);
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
            if (segments.length != 1) {
                writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
                return;
            }

            if ("parse".equals(segments[0])) {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = readBody(req, Map.class);
                String text = payload.getOrDefault("text", "");
                String baseDate = payload.getOrDefault(
                        "baseDate", CurrentUser.today(req, userTime).toString());
                String defaultDate = payload.getOrDefault("defaultDate", baseDate);
                ParsedSchedule parsed = smartScheduler.parseVietnameseScheduleText(
                        text, baseDate, defaultDate, svc.listItems(null), svc.listCalendars());
                writeJson(resp, HttpServletResponse.SC_OK, parsed);
                return;
            }

            if ("resolve-conflict".equals(segments[0])) {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = readBody(req, Map.class);
                CalendarItem moved = svc.moveOrResizeItem(
                        payload.get("itemId"),
                        payload.get("dateStr"),
                        payload.get("startTime"),
                        payload.get("endTime"));
                writeJson(resp, HttpServletResponse.SC_OK, moved);
                return;
            }

            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
        });
    }
}
