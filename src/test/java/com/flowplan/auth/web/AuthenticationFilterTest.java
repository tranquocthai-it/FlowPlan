package com.flowplan.auth.web;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowplan.FlowPlanServer;
import com.flowplan.config.AppConfig;
import com.flowplan.config.AppContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/** ARCH-10 phần 2 + SEC-07: filter xác thực chặn trước servlet, "đăng xuất mọi nơi" thu hồi mọi phiên. */
public class AuthenticationFilterTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();
    private FlowPlanServer server;
    private String baseUrl;

    @BeforeClass
    public void startServerRequiringLogin() throws Exception {
        Path dataDir = Files.createTempDirectory("flowplan-auth-filter");
        AppConfig config =
                AppConfig.fromEnv(Map.of("AUTH_REQUIRED", "true", "FLOWPLAN_DATA_DIR", dataDir.toString()), dataDir);
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(AppContext.create(config, Clock.systemUTC()), 0);
    }

    @AfterClass(alwaysRun = true)
    public void stopServer() {
        server.stop();
    }

    @Test(description = "ARCH-10: chưa đăng nhập thì API dữ liệu trả 401 problem+json, trang công khai vẫn mở")
    public void anonymousRequestsStopAtFilter() throws Exception {
        for (String path : new String[] {"/api/v1/events", "/api/v1/calendars", "/api/events", "/api/calendars"}) {
            HttpResponse<String> resp = send("GET", path, null, null);
            assertEquals(resp.statusCode(), 401, path);
            assertTrue(
                    resp.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"), path);
            JsonNode body = json.readTree(resp.body());
            assertEquals(body.path("status").asInt(), 401, path);
            assertTrue(body.hasNonNull("requestId"), path);
        }
        for (String path : new String[] {"/api/v1/health", "/api/health", "/api/v1/auth/me", "/api/auth/me"}) {
            assertEquals(send("GET", path, null, null).statusCode(), 200, path);
        }
    }

    @Test(description = "SEC-07: đăng xuất mọi nơi thu hồi phiên trên mọi thiết bị, cả API cũ lẫn v1")
    public void logoutEverywhereRevokesOtherDevices() throws Exception {
        String account = "{\"fullName\":\"Phạm Minh\",\"email\":\"minh.all@example.com\",\"password\":\"MatKhau123!\"}";
        assertEquals(send("POST", "/api/v1/auth/register", account, null).statusCode(), 201);
        String credentials = "{\"email\":\"minh.all@example.com\",\"password\":\"MatKhau123!\"}";
        String laptop = sessionCookie(send("POST", "/api/v1/auth/login", credentials, null));
        String phone = sessionCookie(send("POST", "/api/v1/auth/login", credentials, null));
        assertEquals(send("GET", "/api/v1/events", null, phone).statusCode(), 200);

        HttpResponse<String> logoutAll = send("POST", "/api/v1/auth/logout-all", null, laptop);

        assertEquals(logoutAll.statusCode(), 204);
        assertTrue(logoutAll.headers().allValues("Set-Cookie").stream().anyMatch(c -> c.contains("Max-Age=0")));
        assertEquals(send("GET", "/api/v1/events", null, phone).statusCode(), 401);
        assertEquals(send("GET", "/api/events", null, phone).statusCode(), 401);
        assertEquals(send("GET", "/api/v1/events", null, laptop).statusCode(), 401);
        String again = sessionCookie(send("POST", "/api/v1/auth/login", credentials, null));
        assertEquals(send("GET", "/api/v1/events", null, again).statusCode(), 200);
    }

    @Test(description = "SEC-07: đăng xuất mọi nơi cần đăng nhập")
    public void logoutEverywhereRequiresSession() throws Exception {
        assertEquals(send("POST", "/api/v1/auth/logout-all", null, null).statusCode(), 401);
    }

    private HttpResponse<String> send(String method, String path, String body, String cookie) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .method(
                        method,
                        body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (cookie != null) {
            req.header("Cookie", cookie);
        }
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String sessionCookie(HttpResponse<String> resp) {
        assertEquals(resp.statusCode(), 200, resp.body());
        return resp.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("FLOWPLAN_SESSION="))
                .map(c -> c.substring(0, c.indexOf(';')))
                .findFirst()
                .orElseThrow();
    }
}
