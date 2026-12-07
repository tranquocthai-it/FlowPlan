package com.flowplan.servlet;

import com.flowplan.config.AppContext;
import com.flowplan.model.ApiError;
import com.flowplan.model.UserAccount;
import com.flowplan.service.NotFoundException;
import com.flowplan.service.ScheduleService;
import com.flowplan.service.UnauthorizedException;
import com.flowplan.service.ValidationException;
import com.flowplan.util.JsonMapper;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public abstract class BaseJsonServlet extends HttpServlet {

    protected ScheduleService resolveScheduleService(HttpServletRequest req) {
        AppContext ctx = AppContext.getInstance();
        Optional<UserAccount> user = ctx.getAuthService().authenticateRequest(req);
        if (user.isPresent()) {
            return ctx.getScheduleServiceForUser(user.get().getId());
        }
        if (!ctx.isAuthRequired()) {
            return ctx.getScheduleService();
        }
        throw new UnauthorizedException("Phiên đăng nhập đã hết hạn hoặc chưa đăng nhập.");
    }

    protected <T> T readBody(HttpServletRequest req, Class<T> clazz) throws IOException {
        req.setCharacterEncoding(StandardCharsets.UTF_8.name());
        return JsonMapper.get().readValue(req.getInputStream(), clazz);
    }

    protected void writeJson(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentType("application/json; charset=UTF-8");
        JsonMapper.get().writeValue(resp.getOutputStream(), payload);
    }

    protected void writeError(HttpServletResponse resp, int status, String field, String message) throws IOException {
        writeJson(resp, status, new ApiError(status, field, message));
    }

    protected void handleSafely(HttpServletResponse resp, ThrowingRunnable action) throws IOException {
        try {
            action.run();
        } catch (UnauthorizedException ex) {
            writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, null, ex.getMessage());
        } catch (ValidationException ex) {
            writeError(resp, HttpServletResponse.SC_BAD_REQUEST, ex.getField(), ex.getMessage());
        } catch (NotFoundException ex) {
            writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, ex.getMessage());
        } catch (IllegalArgumentException ex) {
            writeError(resp, HttpServletResponse.SC_BAD_REQUEST, null, ex.getMessage());
        } catch (Exception ex) {
            writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, null, "Lỗi hệ thống: " + ex.getMessage());
        }
    }

    protected String[] pathSegments(HttpServletRequest req) {
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.isBlank() || "/".equals(pathInfo)) {
            return new String[0];
        }
        String trimmed = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }

    @FunctionalInterface
    protected interface ThrowingRunnable {
        void run() throws Exception;
    }
}
