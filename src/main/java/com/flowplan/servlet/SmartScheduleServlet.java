package com.flowplan.servlet;

import com.flowplan.config.AppContext;
import com.flowplan.model.CalendarItem;
import com.flowplan.model.FreeSlot;
import com.flowplan.model.ParsedSchedule;
import com.flowplan.model.WeeklyTimeDna;
import com.flowplan.repository.JsonFileScheduleRepository;
import com.flowplan.service.ScheduleService;
import com.flowplan.service.SmartSchedulerService;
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

    private SmartSchedulerService smartService() {
        return AppContext.getInstance().getSmartSchedulerService();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(resp, () -> {
            ScheduleService svc = resolveScheduleService(req);
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
                return;
            }
            String date = req.getParameter("date");
            if (date == null || date.isBlank()) {
                date = JsonFileScheduleRepository.DEFAULT_TODAY;
            }

            if ("insights".equals(segments[0])) {
                WeeklyTimeDna dna = smartService().analyzeWeeklyTimeDna(
                        svc.listItems(null),
                        svc.listCalendars(),
                        date
                );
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
                List<FreeSlot> slots = smartService().findBestFreeSlots(
                        svc.listItems(null),
                        svc.listCalendars(),
                        date,
                        duration,
                        period
                );
                writeJson(resp, HttpServletResponse.SC_OK, slots);
                return;
            }

            writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(resp, () -> {
            ScheduleService svc = resolveScheduleService(req);
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
                return;
            }

            if ("parse".equals(segments[0])) {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = readBody(req, Map.class);
                String text = payload.getOrDefault("text", "");
                String baseDate = payload.getOrDefault("baseDate", JsonFileScheduleRepository.DEFAULT_TODAY);
                ParsedSchedule parsed = smartService().parseVietnameseScheduleText(
                        text,
                        baseDate,
                        svc.listItems(null),
                        svc.listCalendars()
                );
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
                        payload.get("endTime")
                );
                writeJson(resp, HttpServletResponse.SC_OK, moved);
                return;
            }

            writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
        });
    }
}
