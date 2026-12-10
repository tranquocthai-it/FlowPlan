package com.flowplan.web;

import com.flowplan.servlet.BaseJsonServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Một servlet cho toàn bộ {@code /api/v1/*}: tìm route trong {@link Router} rồi gọi handler (ARCH-05).
 *
 * <p>Đường dẫn không tồn tại trả 404, sai phương thức trả 405 kèm header {@code Allow}; mọi lỗi theo problem+json
 * như API cũ.
 */
public class ApiV1Servlet extends BaseJsonServlet {

    private final transient Router router;

    public ApiV1Servlet(Router router) {
        this.router = router;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            String path = req.getPathInfo() == null ? "/" : req.getPathInfo();
            switch (router.match(req.getMethod(), path)) {
                case Router.Found found ->
                    found.route().handler().handle(new RouteContext(req, resp, found.pathParams()));
                case Router.MethodNotAllowed notAllowed -> {
                    resp.setHeader("Allow", String.join(", ", notAllowed.allowed()));
                    writeError(
                            req,
                            resp,
                            HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                            null,
                            "Đường dẫn này không hỗ trợ phương thức " + req.getMethod() + ".");
                }
                case Router.NotFound notFound ->
                    writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn API không tồn tại.");
            }
        });
    }
}
