package com.flowplan.shared.http.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;

/**
 * Header bảo mật cho mọi phản hồi (ARCH-10).
 *
 * <p>CSP chỉ cho phép tài nguyên của chính trang, cộng các nguồn ngoài frontend đang dùng: font Google, âm thanh
 * Phòng Tập Trung (mixkit). Script chỉ từ chính trang: GSAP được Vite đóng gói cùng ứng dụng (ARCH-11). {@code style-src 'unsafe-inline'} còn cần vì JS gán style trực tiếp
 * (TECH-03); bỏ được sau ARCH-11. HSTS chỉ gửi khi request đến qua HTTPS (trực tiếp hoặc proxy báo
 * {@code X-Forwarded-Proto}).
 */
public class SecurityHeadersFilter implements Filter {

    static final String CONTENT_SECURITY_POLICY = String.join(
            "; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com",
            "font-src 'self' https://fonts.gstatic.com",
            "img-src 'self' data: blob:",
            "media-src 'self' https://assets.mixkit.co",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    static final String HSTS = "max-age=31536000; includeSubDomains";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest req && response instanceof HttpServletResponse resp) {
            resp.setHeader("Content-Security-Policy", CONTENT_SECURITY_POLICY);
            resp.setHeader("X-Content-Type-Options", "nosniff");
            resp.setHeader("X-Frame-Options", "DENY");
            resp.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
            resp.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()");
            if (isHttps(req)) {
                resp.setHeader("Strict-Transport-Security", HSTS);
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean isHttps(HttpServletRequest req) {
        if (req.isSecure()) {
            return true;
        }
        String proto = req.getHeader("X-Forwarded-Proto");
        return proto != null && proto.toLowerCase(Locale.ROOT).startsWith("https");
    }
}
