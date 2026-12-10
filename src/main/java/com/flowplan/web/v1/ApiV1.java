package com.flowplan.web.v1;

import com.flowplan.service.AuthService;
import com.flowplan.service.SmartSchedulerService;
import com.flowplan.service.UserWorkspaces;
import com.flowplan.servlet.WorkspaceResolver;
import com.flowplan.util.UserTime;
import com.flowplan.web.Router;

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
