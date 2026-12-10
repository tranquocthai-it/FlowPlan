package com.flowplan.shared.http;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.flowplan.FlowPlanServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * ARCH-11 phần 2 (ADR 0006): giao diện được Vite build, tên file có mã băm thay cho {@code ?v=} sửa tay. File có mã
 * băm được cache lâu dài, {@code index.html} luôn hỏi lại server; không còn tải script từ CDN.
 */
public class StaticAssetsTest {

    private static final Pattern MODULE_SCRIPT =
            Pattern.compile("<script type=\"module\"[^>]*src=\"(/assets/[\\w.-]+-[\\w-]{8}\\.js)\"");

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

    @Test(description = "ARCH-11: index.html trỏ tới bundle có mã băm, không dùng ?v= và không tải script từ CDN")
    public void indexReferencesHashedBundle() throws Exception {
        HttpResponse<String> index = get("/");

        assertEquals(index.statusCode(), 200);
        assertTrue(
                MODULE_SCRIPT.matcher(index.body()).find(), "thiếu <script type=module> có mã băm:\n" + index.body());
        assertFalse(index.body().contains("?v="), "còn cache-busting sửa tay");
        assertFalse(index.body().contains("cdn.jsdelivr.net"), "còn tải script từ CDN");
        assertTrue(index.headers().firstValue("Cache-Control").orElse("").contains("no-cache"));
    }

    @Test(description = "ARCH-11: file có mã băm được cache một năm (immutable), đúng kiểu JavaScript")
    public void hashedAssetsAreImmutable() throws Exception {
        Matcher m = MODULE_SCRIPT.matcher(get("/").body());
        assertTrue(m.find());

        HttpResponse<String> bundle = get(m.group(1));

        assertEquals(bundle.statusCode(), 200);
        assertTrue(bundle.headers().firstValue("Content-Type").orElse("").startsWith("application/javascript"));
        assertEquals(bundle.headers().firstValue("Cache-Control").orElse(""), "public, max-age=31536000, immutable");
    }

    @Test(description = "ARCH-11: CSP chỉ cho chạy script của chính trang")
    public void scriptsOnlyFromSelf() throws Exception {
        String csp = get("/").headers().firstValue("Content-Security-Policy").orElse("");
        assertTrue(csp.contains("script-src 'self';"), csp);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create(baseUrl + path)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
