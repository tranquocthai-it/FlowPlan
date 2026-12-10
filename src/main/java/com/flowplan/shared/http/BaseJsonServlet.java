package com.flowplan.shared.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.flowplan.shared.error.ConflictException;
import com.flowplan.shared.error.NotFoundException;
import com.flowplan.shared.error.TooManyRequestsException;
import com.flowplan.shared.error.UnauthorizedException;
import com.flowplan.shared.error.ValidationException;
import com.flowplan.shared.http.filter.RequestIdFilter;
import com.flowplan.shared.json.JsonMapper;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class BaseJsonServlet extends HttpServlet {

    private static final Logger LOG = LoggerFactory.getLogger(BaseJsonServlet.class);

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

    /** Trả lỗi dạng {@code application/problem+json} (RFC 9457) kèm mã tra cứu của request (ARCH-04). */
    protected void writeError(
            HttpServletRequest req, HttpServletResponse resp, int status, String field, String message)
            throws IOException {
        writeProblem(req, resp, status, field, message);
    }

    /** Như {@link #writeError}, dùng được cả ngoài servlet (filter xác thực, ARCH-10). */
    public static void writeProblem(
            HttpServletRequest req, HttpServletResponse resp, int status, String field, String message)
            throws IOException {
        ProblemDetail problem =
                ProblemDetail.of(status, message, req.getRequestURI(), RequestIdFilter.currentId(req), field);
        resp.setStatus(status);
        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentType(ProblemDetail.MEDIA_TYPE + "; charset=UTF-8");
        JsonMapper.get().writeValue(resp.getOutputStream(), problem);
    }

    /**
     * Chạy xử lý của một endpoint và đổi exception thành mã HTTP.
     *
     * <p>Lỗi ngoài dự kiến (500) chỉ trả câu chung kèm mã tra cứu; exception đầy đủ được ghi log với cùng mã đó
     * (SEC-08).
     */
    protected void handleSafely(HttpServletRequest req, HttpServletResponse resp, ThrowingRunnable action)
            throws IOException {
        try {
            action.run();
        } catch (TooManyRequestsException ex) {
            resp.setHeader("Retry-After", String.valueOf(ex.retryAfterSeconds()));
            writeError(req, resp, 429, null, ex.getMessage());
        } catch (UnauthorizedException ex) {
            writeError(req, resp, HttpServletResponse.SC_UNAUTHORIZED, null, ex.getMessage());
        } catch (ValidationException ex) {
            writeError(req, resp, HttpServletResponse.SC_BAD_REQUEST, ex.getField(), ex.getMessage());
        } catch (NotFoundException ex) {
            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, ex.getMessage());
        } catch (ConflictException ex) {
            writeError(req, resp, HttpServletResponse.SC_CONFLICT, null, ex.getMessage());
        } catch (JsonProcessingException ex) {
            writeError(req, resp, HttpServletResponse.SC_BAD_REQUEST, null, "Dữ liệu gửi lên không phải JSON hợp lệ.");
        } catch (IllegalArgumentException ex) {
            writeError(req, resp, HttpServletResponse.SC_BAD_REQUEST, null, ex.getMessage());
        } catch (Exception ex) {
            LOG.error("Lỗi không xử lý được: {} {}", req.getMethod(), req.getRequestURI(), ex);
            String requestId = RequestIdFilter.currentId(req);
            writeError(
                    req,
                    resp,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    null,
                    "Đã có lỗi phía máy chủ. Khi báo lỗi, vui lòng gửi kèm mã tra cứu " + requestId + ".");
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
