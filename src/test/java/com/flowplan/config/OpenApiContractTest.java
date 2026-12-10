package com.flowplan.config;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.fail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.flowplan.FlowPlanServer;
import com.flowplan.shared.http.ProblemDetail;
import com.flowplan.shared.http.Router;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
 * ARCH-05: test hợp đồng giữa code và {@code openapi.yaml} (src/main/resources, phục vụ tại {@code /docs}).
 *
 * <p>Kiểm tra ba điều: danh sách route bằng danh sách đường dẫn trong spec; tên trường của mỗi DTO bằng thuộc tính
 * của schema cùng tên; phản hồi thật của server có mã HTTP được khai báo và body khớp schema (đủ trường bắt buộc,
 * không có trường lạ).
 */
public class OpenApiContractTest {

    private static final List<String> DTO_PACKAGES = List.of(
            "com.flowplan.auth.web",
            "com.flowplan.schedule.web",
            "com.flowplan.assistant.web",
            "com.flowplan.shared.http");

    private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "delete", "patch");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newHttpClient();
    /** Cookie phiên, gửi lại ở các lần gọi sau như trình duyệt. */
    private String sessionCookie;

    private JsonNode spec;
    private FlowPlanServer server;
    private String baseUrl;

    @BeforeClass
    public void loadSpecAndStartServer() throws Exception {
        try (InputStream in = OpenApiContractTest.class.getResourceAsStream("/openapi.yaml")) {
            spec = new ObjectMapper(new YAMLFactory()).readTree(in);
        }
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
        for (Router.Route route : ApiV1.router(new ApiV1.Services(null, null, null, null, null, false, "memory"))
                .routes()) {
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

    /** ARCH-06: DTO nằm trong gói web của từng tính năng, ProblemDetail và HealthDto nằm trong shared.http. */
    private static Class<?> dtoClass(String schemaName) throws ClassNotFoundException {
        for (String pkg : DTO_PACKAGES) {
            try {
                return Class.forName(pkg + "." + schemaName);
            } catch (ClassNotFoundException notHere) {
                // thử gói tiếp theo
            }
        }
        throw new ClassNotFoundException("không tìm thấy DTO cho schema " + schemaName);
    }

    @Test(description = "ARCH-05: trường của mỗi DTO trùng thuộc tính của schema cùng tên")
    public void dtoFieldsMatchSchemas() throws Exception {
        Iterator<Map.Entry<String, JsonNode>> schemas =
                spec.path("components").path("schemas").fields();
        int checked = 0;
        while (schemas.hasNext()) {
            Map.Entry<String, JsonNode> schema = schemas.next();
            Class<?> type = dtoClass(schema.getKey());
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

    @Test(description = "ARCH-05: health, tài khoản và phiên khớp spec")
    public void healthAndAuthResponsesMatchSpec() throws Exception {
        call("GET", "/health", "/health", null, 200);
        JsonNode anonymous = call("GET", "/auth/me", "/auth/me", null, 200);
        assertTrue(anonymous.path("user").isNull());

        String register = "{\"fullName\":\"Nguyễn An\",\"email\":\"an.v1@example.com\","
                + "\"password\":\"MatKhau123!\",\"baseDate\":\"2026-12-10\"}";
        JsonNode session = call("POST", "/auth/register", "/auth/register", register, 201);
        assertTrue(session.path("authenticated").asBoolean());

        JsonNode me = call("GET", "/auth/me", "/auth/me", null, 200);
        assertEquals(me.path("user").path("email").asText(), "an.v1@example.com");
        JsonNode profile = call("PUT", "/auth/profile", "/auth/profile", "{\"photoCaption\":\"  Góc học tập  \"}", 200);
        assertEquals(profile.path("photoCaption").asText(), "Góc học tập");

        call("POST", "/auth/logout", "/auth/logout", null, 204);
        call("PUT", "/auth/profile", "/auth/profile", "{}", 401);
        call(
                "POST",
                "/auth/login",
                "/auth/login",
                "{\"email\":\"an.v1@example.com\",\"password\":\"MatKhau123!\"}",
                200);
        call("POST", "/auth/login", "/auth/login", "{\"email\":\"an.v1@example.com\",\"password\":\"sai\"}", 401);
        call("POST", "/auth/logout", "/auth/logout", null, 204);
    }

    @Test(description = "ARCH-05: trợ lý lịch (Gõ nhanh, thống kê tuần, khung giờ trống) khớp spec")
    public void assistantResponsesMatchSpec() throws Exception {
        call("POST", "/events/reset", "/events/reset", "{\"baseDate\":\"2026-12-01\"}", 204);
        JsonNode parsed = call(
                "POST",
                "/assistant/parse",
                "/assistant/parse",
                "{\"text\":\"họp nhóm 9h sáng mai\",\"baseDate\":\"2026-12-01\"}",
                200);
        assertEquals(parsed.path("startDate").asText(), "2026-12-02");

        JsonNode insights = call("GET", "/assistant/insights?date=2026-12-01", "/assistant/insights", null, 200);
        assertTrue(insights.path("totalMinutes").asInt() > 0);
        call(
                "GET",
                "/assistant/free-slots?date=2026-12-01&duration=30&period=morning",
                "/assistant/free-slots",
                null,
                200);
        call("GET", "/assistant/free-slots?duration=abc", "/assistant/free-slots", null, 400);
        call("GET", "/assistant/free-slots?period=night", "/assistant/free-slots", null, 400);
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

    private void assertMatchesSchema(JsonNode actual, JsonNode declared, String where) {
        JsonNode schema = resolve(declared);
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

        // Đi sâu vào trường lồng nhau (vd SessionDto.user, WeeklyInsightsDto.conflicts[].first).
        actual.fields().forEachRemaining(field -> {
            JsonNode value = field.getValue();
            if (value.isNull() || !(value.isObject() || value.isArray())) {
                return;
            }
            JsonNode propertySchema = objectBranch(schema.path("properties").path(field.getKey()));
            if (propertySchema != null) {
                assertMatchesSchema(value, propertySchema, where + "." + field.getKey());
            }
        });
    }

    /** Nhánh object / mảng của một schema thuộc tính ({@code $ref}, {@code oneOf: [$ref, null]} hoặc mảng). */
    private JsonNode objectBranch(JsonNode propertySchema) {
        if (propertySchema.has("$ref")) {
            return propertySchema;
        }
        if ("array".equals(propertySchema.path("type").asText())
                && propertySchema.path("items").has("$ref")) {
            return propertySchema;
        }
        for (JsonNode option : propertySchema.path("oneOf")) {
            if (option.has("$ref")) {
                return option;
            }
        }
        return null;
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
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + url))
                .header("Content-Type", "application/json")
                .method(
                        method,
                        body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (sessionCookie != null) {
            req.header("Cookie", sessionCookie);
        }
        HttpResponse<String> resp = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        resp.headers().firstValue("Set-Cookie").ifPresent(header -> {
            String pair = header.split(";", 2)[0];
            sessionCookie = header.contains("Max-Age=0") || pair.endsWith("=") ? null : pair;
        });
        return resp;
    }
}
