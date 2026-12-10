package com.flowplan.auth.web;

import com.flowplan.auth.application.AuthService;
import com.flowplan.auth.domain.UserAccount;
import com.flowplan.shared.http.BaseJsonServlet;
import com.flowplan.shared.http.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * Filter xác thực cho {@code /api/*} (ARCH-10): đọc token một lần, đặt người dùng vào request ({@link CurrentUser}).
 * Khi bắt buộc đăng nhập, request không có phiên hợp lệ dừng ở đây với 401, trừ các đường dẫn công khai.
 */
public final class AuthenticationFilter extends HttpFilter {

    static final String ACCOUNT_ATTRIBUTE = AuthenticationFilter.class.getName() + ".account";

    /** Đường dẫn mở cho người chưa đăng nhập (tính từ sau context path). */
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/health",
            "/api/auth/me",
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/logout",
            "/api/v1/health",
            "/api/v1/auth/me",
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/logout");

    private final transient AuthService authService;
    private final boolean authRequired;

    public AuthenticationFilter(AuthService authService, boolean authRequired) {
        this.authService = authService;
        this.authRequired = authRequired;
    }

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        Optional<UserAccount> user = authService.authenticateRequest(req);
        if (user.isPresent()) {
            req.setAttribute(ACCOUNT_ATTRIBUTE, user.get());
            CurrentUser.set(req, user.get().getId(), AuthService.zoneOf(user.get()));
        } else if (authRequired && !isPublic(req)) {
            BaseJsonServlet.writeProblem(
                    req,
                    resp,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    null,
                    "Phiên đăng nhập đã hết hạn hoặc chưa đăng nhập.");
            return;
        }
        chain.doFilter(req, resp);
    }

    /** Tài khoản filter đã xác thực cho request này, nếu có. */
    public static Optional<UserAccount> currentAccount(HttpServletRequest req) {
        return Optional.ofNullable((UserAccount) req.getAttribute(ACCOUNT_ATTRIBUTE));
    }

    private static boolean isPublic(HttpServletRequest req) {
        if ("OPTIONS".equals(req.getMethod())) {
            return true;
        }
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return PUBLIC_PATHS.contains(path);
    }
}
