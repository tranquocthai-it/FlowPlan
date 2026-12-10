package com.flowplan.shared.http;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowplan.FlowPlanServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.slf4j.LoggerFactory;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** ARCH-04 + SEC-08: mọi lỗi API trả {@code application/problem+json} có {@code requestId}, không lộ chi tiết nội bộ. */
public class ApiErrorResponseTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newHttpClient();
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private FlowPlanServer server;
    private String baseUrl;

    @BeforeClass
    public void startServer() throws Exception {
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(0);
        logs.start();
        ((Logger) LoggerFactory.getLogger("com.flowplan")).addAppender(logs);
    }

    @AfterClass(alwaysRun = true)
    public void stopServer() {
        ((Logger) LoggerFactory.getLogger("com.flowplan")).detachAppender(logs);
        server.stop();
    }

    @BeforeMethod
    public void clearLogs() {
        logs.list.clear();
    }

    @Test(description = "SEC-08: lỗi 500 chỉ trả thông báo chung + requestId; chi tiết nằm trong log server")
    public void unexpectedErrorDoesNotLeakInternals() throws Exception {
        // "text" là số: servlet ép kiểu sang String và ném ClassCastException (lỗi ngoài dự kiến).
        HttpResponse<String> resp = post("/api/schedule/parse", "{\"text\": 5}");

        assertEquals(resp.statusCode(), 500);
        assertProblemJson(resp);
        assertFalse(resp.body().contains("java."), "không được lộ tên lớp Java: " + resp.body());
        assertFalse(resp.body().contains("ClassCast"), resp.body());

        String requestId = JSON.readTree(resp.body()).path("requestId").asText();
        ILoggingEvent logged = logs.list.stream()
                .filter(e -> e.getThrowableProxy() != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("lỗi 500 phải được ghi log kèm stack trace"));
        assertEquals(logged.getMDCPropertyMap().get("requestId"), requestId);
        assertEquals(logged.getThrowableProxy().getClassName(), ClassCastException.class.getName());
    }

    @Test(description = "ARCH-04: JSON hỏng là lỗi của client (400), không phải 500")
    public void malformedJsonIsBadRequest() throws Exception {
        HttpResponse<String> resp = post("/api/events", "{\"title\": ");

        assertEquals(resp.statusCode(), 400);
        assertProblemJson(resp);
        assertFalse(resp.body().contains("com.fasterxml"), resp.body());
    }

    @Test(description = "ARCH-04: lỗi nghiệp vụ giữ mã HTTP, thông báo tiếng Việt và trường lỗi")
    public void knownErrorsKeepStatusAndDetail() throws Exception {
        HttpResponse<String> notFound = get("/api/events/khong-ton-tai", null);
        assertEquals(notFound.statusCode(), 404);
        assertProblemJson(notFound);
        assertEquals(JSON.readTree(notFound.body()).path("instance").asText(), "/api/events/khong-ton-tai");

        HttpResponse<String> invalid = post("/api/events", "{\"title\": \"\"}");
        assertEquals(invalid.statusCode(), 400);
        assertProblemJson(invalid);
        assertFalse(JSON.readTree(invalid.body()).path("field").asText().isBlank());
    }

    @Test(description = "ARCH-04: X-Request-Id hợp lệ từ client được giữ, giá trị lạ được thay")
    public void requestIdHeader() throws Exception {
        HttpResponse<String> kept = get("/api/health", "abc-123_XYZ");
        assertEquals(kept.headers().firstValue("X-Request-Id").orElse(null), "abc-123_XYZ");

        HttpResponse<String> replaced = get("/api/health", "bad id with spaces");
        String id = replaced.headers().firstValue("X-Request-Id").orElse(null);
        assertNotNull(id);
        assertNotEquals(id, "bad id with spaces");
        assertTrue(id.matches("[A-Za-z0-9_-]{8,64}"), id);
    }

    private static void assertProblemJson(HttpResponse<String> resp) throws Exception {
        String contentType = resp.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.startsWith("application/problem+json"), "Content-Type: " + contentType);
        JsonNode body = JSON.readTree(resp.body());
        assertEquals(body.path("status").asInt(), resp.statusCode());
        assertFalse(body.path("title").asText().isBlank(), resp.body());
        assertFalse(body.path("detail").asText().isBlank(), resp.body());
        String requestId = body.path("requestId").asText();
        assertFalse(requestId.isBlank(), resp.body());
        assertEquals(resp.headers().firstValue("X-Request-Id").orElse(null), requestId);
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String requestId) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (requestId != null) {
            req.header("X-Request-Id", requestId);
        }
        return http.send(req.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
