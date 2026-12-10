package com.flowplan.auth.web;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowplan.FlowPlanServer;
import com.flowplan.config.AppConfig;
import com.flowplan.config.AppContext;
import com.flowplan.shared.time.UserTime;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * ARCH-08 phần 2: mỗi người dùng có múi giờ riêng. Đồng hồ cố định lúc 2026-12-13T20:00Z: ở Việt Nam đã là thứ Hai
 * 14/12 (tuần mới), ở New York vẫn là Chủ nhật 13/12 (tuần bắt đầu 07/12).
 */
public class UserTimeZoneTest {

    private static final Instant NOW = Instant.parse("2026-12-13T20:00:00Z");
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();
    private FlowPlanServer server;
    private String baseUrl;

    @BeforeClass
    public void startServer() throws Exception {
        Path dataDir = Files.createTempDirectory("flowplan-timezone");
        AppConfig config = AppConfig.fromEnv(Map.of("FLOWPLAN_DATA_DIR", dataDir.toString()), dataDir);
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(AppContext.create(config, Clock.fixed(NOW, ZoneOffset.UTC)), 0);
    }

    @AfterClass(alwaysRun = true)
    public void stopServer() {
        server.stop();
    }

    @Test(description = "ARCH-08: 'hôm nay' theo múi giờ truyền vào, không theo múi giờ mặc định")
    public void todayInGivenZone() {
        UserTime time = new UserTime(UserTime.DEFAULT_ZONE, Clock.fixed(NOW, ZoneOffset.UTC));
        assertEquals(time.today(), LocalDate.of(2026, 12, 14));
        assertEquals(time.today(ZoneId.of("America/New_York")), LocalDate.of(2026, 12, 13));
    }

    @Test(description = "ARCH-08: đăng ký kèm múi giờ thì thống kê tuần tính theo múi giờ đó")
    public void registeredZoneDrivesToday() throws Exception {
        HttpResponse<String> created =
                send("POST", "/api/v1/auth/register", account("ny@example.com", "America/New_York"), null);
        assertEquals(created.statusCode(), 201, created.body());
        assertEquals(json.readTree(created.body()).path("user").path("timeZone").asText(), "America/New_York");

        assertEquals(weekStart(cookie(created)), "2026-12-07");
    }

    @Test(description = "ARCH-08: không chọn múi giờ thì dùng mặc định máy chủ; đổi trong hồ sơ thì áp dụng ngay")
    public void defaultZoneThenProfileChange() throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/auth/register", account("vn@example.com", null), null);
        String session = cookie(created);
        assertTrue(json.readTree(created.body()).path("user").path("timeZone").isNull());
        assertEquals(weekStart(session), "2026-12-14");

        HttpResponse<String> updated =
                send("PUT", "/api/v1/auth/profile", "{\"timeZone\":\"America/New_York\"}", session);
        assertEquals(updated.statusCode(), 200, updated.body());
        assertEquals(json.readTree(updated.body()).path("timeZone").asText(), "America/New_York");
        assertEquals(weekStart(session), "2026-12-07");
    }

    @Test(description = "ARCH-08: múi giờ không tồn tại bị từ chối với lỗi trường timeZone, cả API cũ lẫn v1")
    public void invalidZoneRejected() throws Exception {
        for (String path : new String[] {"/api/v1/auth/register", "/api/auth/register"}) {
            HttpResponse<String> resp =
                    send("POST", path, account("mars" + path.length() + "@example.com", "Mars/Base"), null);
            assertEquals(resp.statusCode(), 400, path + ": " + resp.body());
            assertEquals(json.readTree(resp.body()).path("field").asText(), "timeZone", path);
        }
    }

    @Test(description = "ARCH-08: API cũ cũng lưu múi giờ khi đăng ký (frontend hiện gọi API cũ)")
    public void legacyRegisterStoresZone() throws Exception {
        HttpResponse<String> created =
                send("POST", "/api/auth/register", account("legacy@example.com", "Europe/Paris"), null);
        assertEquals(created.statusCode(), 201, created.body());
        JsonNode me = json.readTree(
                send("GET", "/api/v1/auth/me", null, cookie(created)).body());
        assertEquals(me.path("user").path("timeZone").asText(), "Europe/Paris");
    }

    private String weekStart(String session) throws Exception {
        HttpResponse<String> resp = send("GET", "/api/v1/assistant/insights", null, session);
        assertEquals(resp.statusCode(), 200, resp.body());
        return json.readTree(resp.body()).path("weekStart").asText();
    }

    private static String account(String email, String zone) {
        return "{\"fullName\":\"Người Dùng\",\"email\":\"" + email + "\",\"password\":\"MatKhau123!\""
                + (zone == null ? "" : ",\"timeZone\":\"" + zone + "\"") + "}";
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

    private static String cookie(HttpResponse<String> resp) {
        return resp.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("FLOWPLAN_SESSION="))
                .map(c -> c.substring(0, c.indexOf(';')))
                .findFirst()
                .orElseThrow();
    }
}
