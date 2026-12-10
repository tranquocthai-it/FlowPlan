package com.flowplan.shared.http;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Bắt mọi đường dẫn {@code /api/*} ngoài {@code /api/v1}: trả 404 problem+json thay vì trang HTML của DefaultServlet.
 *
 * <p>API cũ ({@code /api/auth}, {@code /api/events}, ...) đã bị xóa ở ARCH-12; client dùng {@code /api/v1}.
 */
public class ApiNotFoundServlet extends BaseJsonServlet {

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại. Dùng /api/v1.");
    }
}
