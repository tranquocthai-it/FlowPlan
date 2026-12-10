package com.flowplan.shared.http;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowplan.FlowPlanServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** ARCH-12: API cũ ngoài {@code /api/v1} đã bị xóa; mọi đường dẫn {@code /api/*} lạ trả 404 problem+json. */
public class LegacyApiRemovedTest {

    private static final ObjectMapper JSON = new ObjectMapper();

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

    @DataProvider
    public Object[][] legacyEndpoints() {
        return new Object[][] {
            {"GET", "/api/health"},
            {"GET", "/api/auth/me"},
            {"POST", "/api/auth/login"},
            {"POST", "/api/auth/register"},
            {"GET", "/api/events"},
            {"POST", "/api/events/reset"},
            {"GET", "/api/calendars"},
            {"POST", "/api/schedule/parse"},
            {"GET", "/api/schedule/insights"},
        };
    }

    @Test(dataProvider = "legacyEndpoints", description = "ARCH-12: API cũ trả 404 problem+json")
    public void legacyEndpointIsGone(String method, String path) throws Exception {
        HttpResponse<String> resp = send(method, path, method.equals("POST") ? "{}" : null);

        assertEquals(resp.statusCode(), 404, method + " " + path + ": " + resp.body());
        String contentType = resp.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.startsWith("application/problem+json"), "Content-Type: " + contentType);
        JsonNode body = JSON.readTree(resp.body());
        assertEquals(body.path("instance").asText(), path);
        assertFalse(body.path("requestId").asText().isBlank());
    }

    @Test(description = "ARCH-12: tạo sự kiện qua đường cũ không ghi gì; API v1 vẫn chạy")
    public void legacyWriteDoesNothingAndV1StillWorks() throws Exception {
        int before = JSON.readTree(send("GET", "/api/v1/events", null).body()).size();

        HttpResponse<String> legacy = send("POST", "/api/events", "{\"title\":\"Đường cũ\",\"date\":\"2026-12-10\"}");

        assertEquals(legacy.statusCode(), 404);
        assertEquals(JSON.readTree(send("GET", "/api/v1/events", null).body()).size(), before);
        assertEquals(send("GET", "/api/v1/health", null).statusCode(), 200);
    }

    private HttpResponse<String> send(String method, String path, String json) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (json == null) {
            req.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            req.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
        }
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }
}
