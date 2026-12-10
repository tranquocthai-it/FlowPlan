package com.flowplan.web.v1;

import com.flowplan.servlet.WorkspaceResolver;
import com.flowplan.web.Router;

/** Danh sách route của {@code /api/v1}; phải khớp {@code docs/openapi.yaml} (test hợp đồng kiểm tra). */
public final class ApiV1 {

    private ApiV1() {}

    public static Router router(WorkspaceResolver workspaces) {
        Router router = new Router();
        new EventRoutes(workspaces).register(router);
        new CalendarRoutes(workspaces).register(router);
        return router;
    }
}
