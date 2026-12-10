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
 * Phòng Tập Trung (mixkit). Script chỉ từ chính trang: GSAP được Vite đóng gói cùng ứng dụng (ARCH-11). Style không
 * có {@code 'unsafe-inline'} (TECH-03): giao diện không sinh thuộc tính {@code style="..."}, giá trị động đặt qua CSSOM
 * ({@code shared/ui/dom.js}). HSTS chỉ gửi khi request đến qua HTTPS (trực tiếp hoặc proxy báo
 * {@code X-Forwarded-Proto}).
 */
public class SecurityHeadersFilter implements Filter {

    static final String CONTENT_SECURITY_POLICY = policy("style-src 'self' https://fonts.googleapis.com");

    /**
     * Swagger UI ({@code /docs}) là thư viện ngoài, tự gán style inline; chỉ trang này được {@code 'unsafe-inline'} cho
     * style. Script vẫn chỉ từ chính trang.
     */
    static final String DOCS_CONTENT_SECURITY_POLICY =
            policy("style-src 'self' 'unsafe-inline' https://fonts.googleapis.com");

    private static String policy(String styleSrc) {
        return String.join(
                "; ",
                "default-src 'self'",
                "script-src 'self'",
                styleSrc,
                "font-src 'self' https://fonts.gstatic.com",
                "img-src 'self' data: blob:",
                "media-src 'self' https://assets.mixkit.co",
                "connect-src 'self'",
                "object-src 'none'",
                "base-uri 'self'",
                "form-action 'self'",
                "frame-ancestors 'none'");
    }

    static final String HSTS = "max-age=31536000; includeSubDomains";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest req && response instanceof HttpServletResponse resp) {
            resp.setHeader(
                    "Content-Security-Policy", isDocs(req) ? DOCS_CONTENT_SECURITY_POLICY : CONTENT_SECURITY_POLICY);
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

    private static boolean isDocs(HttpServletRequest req) {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        return path.equals("/docs") || path.startsWith("/docs/");
    }

    private static boolean isHttps(HttpServletRequest req) {
        if (req.isSecure()) {
            return true;
        }
        String proto = req.getHeader("X-Forwarded-Proto");
        return proto != null && proto.toLowerCase(Locale.ROOT).startsWith("https");
    }
}
