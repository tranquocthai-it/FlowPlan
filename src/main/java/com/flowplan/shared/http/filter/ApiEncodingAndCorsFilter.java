package com.flowplan.shared.http.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Servlet Filter chuẩn hóa mã hóa UTF-8 và cấp quyền CORS cho tất cả các yêu cầu /api/*.
 */
public class ApiEncodingAndCorsFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        if (response instanceof HttpServletResponse httpResp && request instanceof HttpServletRequest httpReq) {
            httpResp.setHeader("Access-Control-Allow-Origin", "*");
            httpResp.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
            httpResp.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
            httpResp.setHeader("Cache-Control", "no-store");

            if ("OPTIONS".equalsIgnoreCase(httpReq.getMethod())) {
                httpResp.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return;
            }
        }

        chain.doFilter(request, response);
    }
}
