package com.flowplan.schedule.web;

import com.flowplan.schedule.application.ScheduleService;
import com.flowplan.schedule.application.UserWorkspaces;
import com.flowplan.shared.error.UnauthorizedException;
import com.flowplan.shared.http.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * Chọn không gian lịch cho một request: của người đã đăng nhập (filter xác thực đặt vào {@link CurrentUser}), hoặc mặc
 * định khi không bắt đăng nhập.
 */
public final class WorkspaceResolver {

    private final UserWorkspaces workspaces;
    private final boolean authRequired;

    public WorkspaceResolver(UserWorkspaces workspaces, boolean authRequired) {
        this.workspaces = workspaces;
        this.authRequired = authRequired;
    }

    public ScheduleService resolve(HttpServletRequest req) {
        Optional<String> userId = CurrentUser.id(req);
        if (userId.isPresent()) {
            return workspaces.forUser(userId.get());
        }
        if (!authRequired) {
            return workspaces.defaultWorkspace();
        }
        throw new UnauthorizedException("Phiên đăng nhập đã hết hạn hoặc chưa đăng nhập.");
    }
}
