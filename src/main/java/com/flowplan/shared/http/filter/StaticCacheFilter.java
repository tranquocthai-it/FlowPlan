package com.flowplan.shared.http.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Header cache cho giao diện do Vite build (ARCH-11, ADR 0006). File trong {@code /assets/} có mã băm trong tên đổi
 * tên mỗi khi nội dung đổi, nên cache một năm ({@code immutable}). Các trang còn lại ({@code index.html}) dùng
 * {@code no-cache}: trình duyệt luôn hỏi lại server (ETag) để nhận bản build mới. API và {@code /docs} không bị đụng.
 */
public class StaticCacheFilter implements Filter {

    static final String IMMUTABLE = "public, max-age=31536000, immutable";
    static final String REVALIDATE = "no-cache";

    private static final Pattern HASHED_ASSET = Pattern.compile("/assets/[\\w.-]+-[\\w-]{8}\\.[a-z0-9]+(\\.map)?");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest req && response instanceof HttpServletResponse resp) {
            String path = req.getRequestURI().substring(req.getContextPath().length());
            if (!path.startsWith("/api/") && !path.startsWith("/docs")) {
                resp.setHeader("Cache-Control", HASHED_ASSET.matcher(path).matches() ? IMMUTABLE : REVALIDATE);
            }
        }
        chain.doFilter(request, response);
    }
}
