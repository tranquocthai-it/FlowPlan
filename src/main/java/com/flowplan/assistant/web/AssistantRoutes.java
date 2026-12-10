package com.flowplan.assistant.web;

import com.flowplan.assistant.application.SmartSchedulerService;
import com.flowplan.schedule.application.ScheduleService;
import com.flowplan.schedule.web.WorkspaceResolver;
import com.flowplan.shared.error.ValidationException;
import com.flowplan.shared.http.CurrentUser;
import com.flowplan.shared.http.RouteContext;
import com.flowplan.shared.http.Router;
import com.flowplan.shared.time.UserTime;
import java.util.Set;

/** Route {@code /api/v1/assistant}: Gõ nhanh tiếng Việt, thống kê tuần, khung giờ trống (ARCH-05). */
public final class AssistantRoutes {

    private static final Set<String> PERIODS = Set.of("all", "morning", "afternoon", "evening");

    private final WorkspaceResolver workspaces;
    private final SmartSchedulerService assistant;
    private final UserTime userTime;

    public AssistantRoutes(WorkspaceResolver workspaces, SmartSchedulerService assistant, UserTime userTime) {
        this.workspaces = workspaces;
        this.assistant = assistant;
        this.userTime = userTime;
    }

    public void register(Router router) {
        router.post("/assistant/parse", this::parse)
                .get("/assistant/insights", this::insights)
                .get("/assistant/free-slots", this::freeSlots);
    }

    private void parse(RouteContext ctx) throws Exception {
        ScheduleService svc = workspaces.resolve(ctx.request());
        ParseScheduleRequest body = ctx.body(ParseScheduleRequest.class, ParseScheduleRequest.EMPTY);
        String baseDate = orToday(ctx, body.baseDate());
        String defaultDate = isBlank(body.defaultDate()) ? baseDate : body.defaultDate();
        String text = body.text() == null ? "" : body.text();
        ctx.ok(ParsedScheduleDto.from(assistant.parseVietnameseScheduleText(
                text, baseDate, defaultDate, svc.listItems(null), svc.listCalendars())));
    }

    private void insights(RouteContext ctx) throws Exception {
        ScheduleService svc = workspaces.resolve(ctx.request());
        String date = orToday(ctx, ctx.queryParam("date"));
        ctx.ok(WeeklyInsightsDto.from(assistant.analyzeWeeklyTimeDna(svc.listItems(null), svc.listCalendars(), date)));
    }

    private void freeSlots(RouteContext ctx) throws Exception {
        ScheduleService svc = workspaces.resolve(ctx.request());
        String date = orToday(ctx, ctx.queryParam("date"));
        int duration = parseDuration(ctx.queryParam("duration"));
        String period = isBlank(ctx.queryParam("period")) ? "all" : ctx.queryParam("period");
        if (!PERIODS.contains(period)) {
            throw new ValidationException("period", "Buổi chỉ nhận all, morning, afternoon hoặc evening.");
        }
        ctx.ok(assistant.findBestFreeSlots(svc.listItems(null), svc.listCalendars(), date, duration, period).stream()
                .map(FreeSlotDto::from)
                .toList());
    }

    private static int parseDuration(String raw) {
        if (isBlank(raw)) {
            return 60;
        }
        try {
            int minutes = Integer.parseInt(raw.trim());
            if (minutes >= 5 && minutes <= 720) {
                return minutes;
            }
        } catch (NumberFormatException ignored) {
            // báo lỗi bên dưới
        }
        throw new ValidationException("duration", "Thời lượng phải là số phút từ 5 đến 720.");
    }

    private String orToday(RouteContext ctx, String date) {
        return isBlank(date) ? CurrentUser.today(ctx.request(), userTime).toString() : date;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
