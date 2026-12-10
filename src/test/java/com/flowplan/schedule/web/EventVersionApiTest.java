package com.flowplan.schedule.web;

import static org.testng.Assert.assertEquals;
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
import org.testng.annotations.Test;

/** ARCH-09: API v1 trả {@code version} của sự kiện và từ chối (409) bản sửa dựa trên version đã cũ. */
public class EventVersionApiTest {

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

    @Test(description = "ARCH-09: PUT kèm version cũ nhận 409 problem+json, dữ liệu không bị ghi đè")
    public void staleVersionGetsConflict() throws Exception {
        JsonNode created = JSON.readTree(
                send("POST", "/api/v1/events", body("Bản gốc", null)).body());
        String id = created.path("id").asText();
        assertEquals(created.path("version").asInt(-1), 0);

        HttpResponse<String> first = send("PUT", "/api/v1/events/" + id, body("Sửa lần 1", 0));
        assertEquals(first.statusCode(), 200, first.body());
        assertEquals(JSON.readTree(first.body()).path("version").asInt(), 1);

        HttpResponse<String> stale = send("PUT", "/api/v1/events/" + id, body("Sửa lần 2", 0));
        assertEquals(stale.statusCode(), 409, stale.body());
        assertTrue(stale.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"));

        JsonNode current =
                JSON.readTree(send("GET", "/api/v1/events/" + id, null).body());
        assertEquals(current.path("title").asText(), "Sửa lần 1");
    }

    private static String body(String title, Integer version) {
        return "{\"title\":\"" + title + "\",\"startDate\":\"2026-12-10\""
                + (version == null ? "" : ",\"version\":" + version) + "}";
    }

    private HttpResponse<String> send(String method, String path, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (json == null) {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            b.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
