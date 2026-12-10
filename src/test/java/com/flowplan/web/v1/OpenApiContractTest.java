package com.flowplan.web.v1;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.fail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.flowplan.FlowPlanServer;
import com.flowplan.model.ProblemDetail;
import com.flowplan.web.Router;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * ARCH-05: test hợp đồng giữa code và {@code docs/openapi.yaml}.
 *
 * <p>Kiểm tra ba điều: danh sách route bằng danh sách đường dẫn trong spec; tên trường của mỗi DTO bằng thuộc tính
 * của schema cùng tên; phản hồi thật của server có mã HTTP được khai báo và body khớp schema (đủ trường bắt buộc,
 * không có trường lạ).
 */
public class OpenApiContractTest {

    private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "delete", "patch");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newHttpClient();
    private JsonNode spec;
    private FlowPlanServer server;
    private String baseUrl;

    @BeforeClass
    public void loadSpecAndStartServer() throws Exception {
        spec = new ObjectMapper(new YAMLFactory())
                .readTree(Path.of("docs", "openapi.yaml").toFile());
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(0) + "/api/v1";
    }

    @AfterClass(alwaysRun = true)
    public void stopServer() {
        server.stop();
    }

    @Test(description = "ARCH-05: mọi route trong code đều có trong openapi.yaml và ngược lại")
    public void routesMatchSpec() {
        Set<String> inCode = new TreeSet<>();
        for (Router.Route route : ApiV1.router(null).routes()) {
            inCode.add(route.method() + " " + route.path());
        }
        Set<String> inSpec = new TreeSet<>();
        spec.path("paths")
                .fields()
                .forEachRemaining(path -> path.getValue().fieldNames().forEachRemaining(method -> {
                    if (HTTP_METHODS.contains(method)) {
                        inSpec.add(method.toUpperCase() + " " + path.getKey());
                    }
                }));
        assertEquals(inCode, inSpec);
    }

    @Test(description = "ARCH-05: trường của mỗi DTO trùng thuộc tính của schema cùng tên")
    public void dtoFieldsMatchSchemas() throws Exception {
        Iterator<Map.Entry<String, JsonNode>> schemas =
                spec.path("components").path("schemas").fields();
        int checked = 0;
        while (schemas.hasNext()) {
            Map.Entry<String, JsonNode> schema = schemas.next();
            Class<?> type = "ProblemDetail".equals(schema.getKey())
                    ? ProblemDetail.class
                    : Class.forName(ApiV1.class.getPackageName() + "." + schema.getKey());
            Set<String> fields = new TreeSet<>();
            for (RecordComponent component : type.getRecordComponents()) {
                fields.add(component.getName());
            }
            assertEquals(fields, propertyNames(schema.getValue()), "schema " + schema.getKey());
            checked++;
        }
        assertTrue(checked >= 10, "phải kiểm tra mọi schema, mới thấy " + checked);
    }

    @Test(description = "ARCH-05: phản hồi thật của sự kiện khớp spec (mã HTTP, trường bắt buộc, không trường lạ)")
    public void eventResponsesMatchSpec() throws Exception {
        call("POST", "/events/reset", "/events/reset", "{}", 204);
        call("GET", "/events?q=", "/events", null, 200);

        JsonNode created = call(
                "POST",
                "/events",
                "/events",
                "{\"title\":\"Họp nhóm\",\"startDate\":\"2026-12-10\",\"startTime\":\"09:00\",\"endTime\":\"10:00\"}",
                201);
        String id = created.path("id").asText();
        assertEquals(created.path("endDate").asText(), "2026-12-10", "endDate mặc định bằng startDate");

        call("GET", "/events/" + id, "/events/{id}", null, 200);
        JsonNode replaced = call(
                "PUT",
                "/events/" + id,
                "/events/{id}",
                "{\"kind\":\"task\",\"title\":\"Nộp báo cáo\",\"startDate\":\"2026-12-11\"}",
                200);
        assertEquals(replaced.path("kind").asText(), "task");
        call("POST", "/events/" + id + "/toggle-complete", "/events/{id}/toggle-complete", "{}", 200);
        call(
                "POST",
                "/events/" + id + "/move",
                "/events/{id}/move",
                "{\"startDate\":\"2026-12-12\",\"startTime\":\"14:00\",\"endTime\":\"15:00\"}",
                200);
        JsonNode copy = call("POST", "/events/" + id + "/duplicate", "/events/{id}/duplicate", null, 201);
        call("DELETE", "/events/" + copy.path("id").asText(), "/events/{id}", null, 204);

        call("GET", "/events/khong-ton-tai", "/events/{id}", null, 404);
        call("POST", "/events", "/events", "{\"title\":\"  \",\"startDate\":\"2026-12-10\"}", 400);
    }

    @Test(description = "ARCH-05: phản hồi thật của bộ lịch khớp spec")
    public void calendarResponsesMatchSpec() throws Exception {
        call("GET", "/calendars", "/calendars", null, 200);
        JsonNode created =
                call("POST", "/calendars", "/calendars", "{\"name\":\"Câu lạc bộ\",\"color\":\"#12AB34\"}", 201);
        String id = created.path("id").asText();
        call("PUT", "/calendars/" + id + "/color", "/calendars/{id}/color", "{\"color\":\"#000000\"}", 200);
        call("POST", "/calendars/" + id + "/toggle-visibility", "/calendars/{id}/toggle-visibility", null, 200);
        call("DELETE", "/calendars/" + id, "/calendars/{id}", null, 204);
        call("POST", "/calendars", "/calendars", "{\"name\":\"Sai màu\",\"color\":\"đỏ\"}", 400);
    }

    @Test(description = "ARCH-05: sai phương thức trả 405 kèm header Allow, dạng problem+json")
    public void wrongMethodIsProblem405() throws Exception {
        HttpResponse<String> resp = send("PATCH", "/events", "{}");
        assertEquals(resp.statusCode(), 405);
        assertEquals(resp.headers().firstValue("Allow").orElse(""), "GET, POST");
        assertTrue(resp.headers().firstValue("Content-Type").orElse("").startsWith(ProblemDetail.MEDIA_TYPE));
    }

    /** Gọi API, kiểm tra mã HTTP được khai báo trong spec và body khớp schema; trả body đã đọc. */
    private JsonNode call(String method, String url, String specPath, String body, int expectedStatus)
            throws Exception {
        HttpResponse<String> resp = send(method, url, body);
        assertEquals(resp.statusCode(), expectedStatus, method + " " + url + ": " + resp.body());

        JsonNode operation = spec.path("paths").path(specPath).path(method.toLowerCase());
        if (operation.isMissingNode()) {
            fail("spec thiếu " + method + " " + specPath);
        }
        JsonNode response = resolve(operation.path("responses").path(String.valueOf(expectedStatus)));
        if (response.isMissingNode()) {
            fail("spec không khai báo mã " + expectedStatus + " cho " + method + " " + specPath);
        }
        if (expectedStatus == 204) {
            assertTrue(resp.body().isEmpty(), "204 không có body");
            return JSON.nullNode();
        }
        Map.Entry<String, JsonNode> content = response.path("content").fields().next();
        String contentType = resp.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.startsWith(content.getKey()), "Content-Type " + contentType + " ≠ " + content.getKey());

        JsonNode actual = JSON.readTree(resp.body());
        assertMatchesSchema(actual, content.getValue().path("schema"), method + " " + specPath);
        return actual;
    }

    private void assertMatchesSchema(JsonNode actual, JsonNode schema, String where) {
        schema = resolve(schema);
        if ("array".equals(schema.path("type").asText())) {
            assertTrue(actual.isArray(), where + ": phải là mảng");
            for (JsonNode item : actual) {
                assertMatchesSchema(item, schema.path("items"), where + "[]");
            }
            return;
        }
        assertTrue(actual.isObject(), where + ": phải là object");
        Set<String> actualFields = new TreeSet<>();
        actual.fieldNames().forEachRemaining(actualFields::add);

        Set<String> undocumented = new TreeSet<>(actualFields);
        undocumented.removeAll(propertyNames(schema));
        assertTrue(undocumented.isEmpty(), where + ": trường không có trong spec " + undocumented);

        List<String> missing = new ArrayList<>();
        schema.path("required").forEach(name -> {
            if (!actualFields.contains(name.asText())) {
                missing.add(name.asText());
            }
        });
        assertTrue(missing.isEmpty(), where + ": thiếu trường bắt buộc " + missing);
    }

    private JsonNode resolve(JsonNode node) {
        String ref = node.path("$ref").asText(null);
        if (ref == null) {
            return node;
        }
        JsonNode target = spec;
        for (String part : Arrays.asList(ref.substring(2).split("/"))) {
            target = target.path(part);
        }
        return target;
    }

    private static Set<String> propertyNames(JsonNode schema) {
        Set<String> names = new TreeSet<>();
        schema.path("properties").fieldNames().forEachRemaining(names::add);
        return names;
    }

    private HttpResponse<String> send(String method, String url, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + url))
                .header("Content-Type", "application/json")
                .method(
                        method,
                        body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
