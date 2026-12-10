package com.flowplan.shared.http.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/**
 * Gắn mã tra cứu cho mỗi request {@code /api/*} (ARCH-04).
 *
 * <p>Nhận {@code X-Request-Id} từ client nếu hợp lệ (8–64 ký tự chữ, số, {@code -}, {@code _}), không thì sinh mới.
 * Mã được đặt vào MDC (mọi dòng log trong request đều có), thuộc tính request (để trả trong phản hồi lỗi) và header
 * phản hồi. Cuối request ghi một dòng log truy cập: phương thức, đường dẫn (không có query), mã HTTP, thời gian.
 */
public class RequestIdFilter implements Filter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";
    public static final String ATTRIBUTE = RequestIdFilter.class.getName() + ".requestId";

    private static final Logger ACCESS_LOG = LoggerFactory.getLogger("com.flowplan.access");
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9_-]{8,64}");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest req) || !(response instanceof HttpServletResponse resp)) {
            chain.doFilter(request, response);
            return;
        }
        String requestId = acceptOrCreate(req.getHeader(HEADER));
        req.setAttribute(ATTRIBUTE, requestId);
        resp.setHeader(HEADER, requestId);
        MDC.put(MDC_KEY, requestId);
        long started = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long millis = (System.nanoTime() - started) / 1_000_000;
            ACCESS_LOG.info("{} {} -> {} ({} ms)", req.getMethod(), req.getRequestURI(), resp.getStatus(), millis);
            MDC.remove(MDC_KEY);
        }
    }

    /** Mã của request hiện tại; {@code null} nếu request không đi qua filter. */
    public static String currentId(HttpServletRequest req) {
        Object id = req.getAttribute(ATTRIBUTE);
        return id instanceof String s ? s : null;
    }

    static String acceptOrCreate(String incoming) {
        if (incoming != null && VALID_ID.matcher(incoming).matches()) {
            return incoming;
        }
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
