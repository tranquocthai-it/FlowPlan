package com.flowplan.shared.http.filter;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowplan.FlowPlanServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/** ARCH-10 + SEC-03: header bảo mật trên mọi phản hồi, giới hạn đăng nhập sai trả 429. */
public class SecurityHeadersTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private FlowPlanServer server;
    private String baseUrl;

    @BeforeClass
    public void startServer() throws Exception {
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(0);
    }

    @AfterClass(alwaysRun = true)
    public void stopServer() {
        server.stop();
    }

    @Test(description = "TECH-03: chỉ Swagger UI tại /docs được style inline; giao diện và API thì không")
    public void onlyDocsAllowInlineStyles() throws Exception {
        for (String path : new String[] {"/", "/index.html", "/api/v1/health", "/khong-ton-tai"}) {
            String csp = get(path, false)
                    .headers()
                    .firstValue("Content-Security-Policy")
                    .orElse("");
            assertTrue(csp.contains("style-src 'self'"), path + " CSP: " + csp);
            assertTrue(!csp.contains("'unsafe-inline'"), path + " CSP: " + csp);
        }
        String docs = get("/docs/", false)
                .headers()
                .firstValue("Content-Security-Policy")
                .orElse("");
        assertTrue(docs.contains("style-src 'self' 'unsafe-inline'"), docs);
        assertTrue(docs.contains("script-src 'self'") && !docs.contains("script-src 'self' 'unsafe"), docs);
    }

    @Test(description = "ARCH-10: trang, API và /docs đều có CSP, nosniff, chặn nhúng iframe")
    public void securityHeadersOnEveryResponse() throws Exception {
        for (String path : new String[] {"/", "/api/health", "/api/v1/health", "/docs/", "/khong-ton-tai"}) {
            HttpResponse<String> resp = get(path, false);
            String csp = resp.headers().firstValue("Content-Security-Policy").orElse("");
            assertTrue(csp.contains("default-src 'self'"), path + " CSP: " + csp);
            assertTrue(csp.contains("frame-ancestors 'none'"), path + " CSP: " + csp);
            assertTrue(csp.contains("object-src 'none'"), path + " CSP: " + csp);
            assertEquals(resp.headers().firstValue("X-Content-Type-Options").orElse(""), "nosniff", path);
            assertEquals(resp.headers().firstValue("X-Frame-Options").orElse(""), "DENY", path);
            assertEquals(
                    resp.headers().firstValue("Referrer-Policy").orElse(""), "strict-origin-when-cross-origin", path);
            assertTrue(resp.headers().firstValue("Permissions-Policy").isPresent(), path);
        }
    }

    @Test(description = "ARCH-10: HSTS chỉ gửi khi đi qua HTTPS (proxy báo X-Forwarded-Proto)")
    public void hstsOnlyOverHttps() throws Exception {
        assertFalse(get("/", false)
                .headers()
                .firstValue("Strict-Transport-Security")
                .isPresent());
        assertTrue(get("/", true)
                .headers()
                .firstValue("Strict-Transport-Security")
                .orElse("")
                .startsWith("max-age="));
    }

    @Test(description = "SEC-03: 5 lần sai mật khẩu thì lần sau trả 429 kèm Retry-After, API v1")
    public void loginIsRateLimited() throws Exception {
        String register = "{\"fullName\":\"Trần Bình\",\"email\":\"binh.rl@example.com\",\"password\":\"MatKhau123!\"}";
        assertEquals(post("/api/v1/auth/register", register).statusCode(), 201);

        String wrong = "{\"email\":\"binh.rl@example.com\",\"password\":\"sai-mat-khau\"}";
        for (int i = 0; i < 5; i++) {
            assertEquals(post("/api/v1/auth/login", wrong).statusCode(), 401);
        }

        String right = "{\"email\":\"binh.rl@example.com\",\"password\":\"MatKhau123!\"}";
        for (String path : new String[] {"/api/v1/auth/login"}) {
            HttpResponse<String> locked = post(path, right);
            assertEquals(locked.statusCode(), 429, path);
            assertTrue(locked.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"));
            int retryAfter =
                    Integer.parseInt(locked.headers().firstValue("Retry-After").orElse("0"));
            assertTrue(retryAfter > 0 && retryAfter <= 15 * 60, "Retry-After: " + retryAfter);
            assertEquals(
                    new ObjectMapper().readTree(locked.body()).path("status").asInt(), 429);
        }
    }

    private HttpResponse<String> get(String path, boolean viaHttpsProxy) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (viaHttpsProxy) {
            req.header("X-Forwarded-Proto", "https");
        }
        return http.send(req.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
