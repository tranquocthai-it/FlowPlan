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
import java.util.List;
import java.util.stream.StreamSupport;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * ARCH-11: API v1 đủ cho các thao tác giao diện đang dùng: bỏ / khôi phục một buổi của chuỗi lặp, và tạo lại sự kiện
 * vừa xóa (Hoàn tác) giữ trạng thái hoàn thành và ngày ngoại lệ.
 */
public class EventOccurrenceApiTest {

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

    @Test(description = "ARCH-11: POST /events/{id}/exclusions bỏ một buổi, DELETE .../exclusions/{date} khôi phục")
    public void occurrenceCanBeExcludedAndRestored() throws Exception {
        String id = createWeekly();

        HttpResponse<String> excluded =
                send("POST", "/api/v1/events/" + id + "/exclusions", "{\"date\":\"2026-12-14\"}");
        assertEquals(excluded.statusCode(), 200, excluded.body());
        assertEquals(dates(JSON.readTree(excluded.body()), "excludedDates"), List.of("2026-12-14"));

        HttpResponse<String> restored = send("DELETE", "/api/v1/events/" + id + "/exclusions/2026-12-14", null);
        assertEquals(restored.statusCode(), 200, restored.body());
        assertEquals(dates(JSON.readTree(restored.body()), "excludedDates"), List.of());
    }

    @Test(description = "ARCH-11: ngày bỏ buổi sai định dạng trả 400 kèm field")
    public void invalidExclusionDateIsRejected() throws Exception {
        String id = createWeekly();
        HttpResponse<String> resp = send("POST", "/api/v1/events/" + id + "/exclusions", "{\"date\":\"14/12\"}");
        assertEquals(resp.statusCode(), 400, resp.body());
        assertEquals(JSON.readTree(resp.body()).path("field").asText(), "date");
    }

    @Test(description = "ARCH-11: tạo sự kiện kèm completed / completedDates / excludedDates (Hoàn tác xóa) giữ nguyên")
    public void createKeepsCompletionAndExclusions() throws Exception {
        HttpResponse<String> resp = send(
                "POST",
                "/api/v1/events",
                "{\"title\":\"Khôi phục\",\"startDate\":\"2026-12-07\",\"recurrence\":\"weekly\",\"kind\":\"task\","
                        + "\"completed\":true,\"completedDates\":[\"2026-12-07\"],\"excludedDates\":[\"2026-12-21\"]}");
        assertEquals(resp.statusCode(), 201, resp.body());
        JsonNode body = JSON.readTree(resp.body());
        assertTrue(body.path("completed").asBoolean());
        assertEquals(dates(body, "completedDates"), List.of("2026-12-07"));
        assertEquals(dates(body, "excludedDates"), List.of("2026-12-21"));
    }

    @Test(description = "ARCH-11: Hoàn tác xóa tạo lại đúng mã cũ; mã đang có thì 409, không ghi đè")
    public void createWithIdRestoresDeletedEventOnly() throws Exception {
        String id = createWeekly();
        String body = "{\"id\":\"" + id + "\",\"title\":\"Khôi phục\",\"startDate\":\"2026-12-07\"}";

        assertEquals(send("POST", "/api/v1/events", body).statusCode(), 409, "mã đang tồn tại không được ghi đè");

        assertEquals(send("DELETE", "/api/v1/events/" + id, null).statusCode(), 204);
        HttpResponse<String> restored = send("POST", "/api/v1/events", body);
        assertEquals(restored.statusCode(), 201, restored.body());
        assertEquals(JSON.readTree(restored.body()).path("id").asText(), id);
    }

    private String createWeekly() throws Exception {
        HttpResponse<String> resp = send(
                "POST",
                "/api/v1/events",
                "{\"title\":\"Họp tuần\",\"startDate\":\"2026-12-07\",\"recurrence\":\"weekly\"}");
        assertEquals(resp.statusCode(), 201, resp.body());
        return JSON.readTree(resp.body()).path("id").asText();
    }

    private static List<String> dates(JsonNode body, String field) {
        return StreamSupport.stream(body.path(field).spliterator(), false)
                .map(JsonNode::asText)
                .toList();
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
