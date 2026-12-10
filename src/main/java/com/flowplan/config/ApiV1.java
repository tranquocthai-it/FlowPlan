package com.flowplan.config;

import com.flowplan.assistant.application.SmartSchedulerService;
import com.flowplan.assistant.web.AssistantRoutes;
import com.flowplan.auth.application.AuthService;
import com.flowplan.auth.web.AuthRoutes;
import com.flowplan.schedule.application.UserWorkspaces;
import com.flowplan.schedule.web.CalendarRoutes;
import com.flowplan.schedule.web.EventRoutes;
import com.flowplan.schedule.web.WorkspaceResolver;
import com.flowplan.shared.http.HealthDto;
import com.flowplan.shared.http.Router;
import com.flowplan.shared.time.UserTime;

/** Danh sách route của {@code /api/v1}; phải khớp {@code openapi.yaml} (test hợp đồng kiểm tra). */
public final class ApiV1 {

    /** Các service mà route v1 cần; composition root dựng và truyền vào. */
    public record Services(
            WorkspaceResolver workspaceResolver,
            AuthService auth,
            UserWorkspaces workspaces,
            SmartSchedulerService assistant,
            UserTime userTime,
            boolean authRequired,
            String storage) {}

    private ApiV1() {}

    public static Router router(Services s) {
        Router router = new Router();
        router.get("/health", ctx -> ctx.ok(new HealthDto("ok", s.storage(), s.authRequired())));
        new AuthRoutes(s.auth(), s.workspaces(), s.userTime(), s.authRequired(), s.storage()).register(router);
        new EventRoutes(s.workspaceResolver()).register(router);
        new CalendarRoutes(s.workspaceResolver()).register(router);
        new AssistantRoutes(s.workspaceResolver(), s.assistant(), s.userTime()).register(router);
        return router;
    }
}
