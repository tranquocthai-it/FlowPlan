package com.flowplan.shared.http;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import com.flowplan.FlowPlanServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/** ARCH-05: trang tài liệu API tại /docs. */
public class DocsServletTest {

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

    @Test(description = "ARCH-05: /docs trả Swagger UI, spec và tài nguyên của webjar")
    public void servesSwaggerUiAndSpec() throws Exception {
        assertEquals(get("/docs").statusCode(), 302);

        HttpResponse<String> page = get("/docs/");
        assertEquals(page.statusCode(), 200);
        assertTrue(page.body().contains("swagger-ui-bundle.js"));

        HttpResponse<String> spec = get("/docs/openapi.yaml");
        assertEquals(spec.statusCode(), 200);
        assertTrue(spec.body().startsWith("openapi: 3.1"));

        assertEquals(get("/docs/init.js").statusCode(), 200);
        HttpResponse<String> bundle = get("/docs/swagger-ui/swagger-ui-bundle.js");
        assertEquals(bundle.statusCode(), 200);
        assertTrue(bundle.headers().firstValue("Content-Type").orElse("").startsWith("application/javascript"));
    }

    @Test(description = "ARCH-05: /docs chỉ trả file trong danh sách cho phép")
    public void rejectsOtherPaths() throws Exception {
        assertEquals(get("/docs/logback.xml").statusCode(), 404);
        assertEquals(get("/docs/swagger-ui/%2e%2e/%2e%2e/pom.properties").statusCode(), 404);
        assertEquals(get("/docs/swagger-ui/khong-co.js").statusCode(), 404);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
