package com.flowplan.servlet;

import com.flowplan.model.UserAccount;
import com.flowplan.service.AuthService;
import com.flowplan.service.ScheduleService;
import com.flowplan.service.UnauthorizedException;
import com.flowplan.service.UserWorkspaces;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/** Chọn không gian lịch cho một request: của người đã đăng nhập, hoặc mặc định khi không bắt đăng nhập. */
public final class WorkspaceResolver {

    private final AuthService authService;
    private final UserWorkspaces workspaces;
    private final boolean authRequired;

    public WorkspaceResolver(AuthService authService, UserWorkspaces workspaces, boolean authRequired) {
        this.authService = authService;
        this.workspaces = workspaces;
        this.authRequired = authRequired;
    }

    public ScheduleService resolve(HttpServletRequest req) {
        Optional<UserAccount> user = authService.authenticateRequest(req);
        if (user.isPresent()) {
            return workspaces.forUser(user.get().getId());
        }
        if (!authRequired) {
            return workspaces.defaultWorkspace();
        }
        throw new UnauthorizedException("Phiên đăng nhập đã hết hạn hoặc chưa đăng nhập.");
    }
}
