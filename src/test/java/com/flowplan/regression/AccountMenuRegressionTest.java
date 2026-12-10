package com.flowplan.regression;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowplan.FlowPlanServer;
import com.flowplan.config.AppConfig;
import com.flowplan.config.AppContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.RequestOptions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * ARCH-11 + SEC-07: menu tài khoản có "Đăng xuất mọi nơi" và chọn múi giờ. Server bắt buộc đăng nhập, mỗi test dùng
 * tài khoản riêng. Tách riêng khỏi bộ test môn Kiểm thử nâng cao.
 */
public class AccountMenuRegressionTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private Path dataDir;
    private FlowPlanServer server;
    private String baseUrl;
    private Playwright playwright;
    private Browser browser;
    private BrowserContext laptop;
    private BrowserContext phone;

    @BeforeClass
    public void start() throws Exception {
        dataDir = Files.createTempDirectory("flowplan-arch11");
        AppConfig config =
                AppConfig.fromEnv(Map.of("AUTH_REQUIRED", "true", "FLOWPLAN_DATA_DIR", dataDir.toString()), dataDir);
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(AppContext.create(config, Clock.systemUTC()), 0);
        playwright = Playwright.create();
        browser = launchBrowser();
    }

    @AfterMethod(alwaysRun = true)
    public void closeContexts() {
        for (BrowserContext ctx : new BrowserContext[] {laptop, phone}) {
            if (ctx != null) {
                ctx.close();
            }
        }
        laptop = null;
        phone = null;
    }

    @AfterClass(alwaysRun = true)
    public void stop() throws IOException {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
        if (server != null) {
            server.stop();
        }
        try (Stream<Path> files = Files.walk(dataDir)) {
            files.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
        }
    }

    @Test(description = "SEC-07: bấm Đăng xuất mọi nơi thì máy này về màn đăng nhập, phiên trên máy khác cũng hết hạn")
    public void logoutEverywhereEndsAllSessions() throws Exception {
        String email = newEmail();
        laptop = browser.newContext();
        phone = browser.newContext();
        register(laptop, email);
        login(phone, email);
        assertTrue(me(phone).path("authenticated").asBoolean(), "máy thứ hai phải đang đăng nhập");

        Page page = openWorkspace(laptop);
        page.getByTestId("btn-user-menu").click();
        page.getByTestId("btn-logout-all").click();

        assertThat(page.getByTestId("auth-screen")).isVisible();
        assertFalse(me(phone).path("authenticated").asBoolean(), "phiên trên máy khác phải bị thu hồi");
    }

    @Test(description = "ARCH-08 + ARCH-11: chọn múi giờ trong menu tài khoản thì lưu vào hồ sơ")
    public void timeZoneCanBeChangedFromAccountMenu() throws Exception {
        laptop = browser.newContext(new Browser.NewContextOptions().setTimezoneId("Asia/Ho_Chi_Minh"));
        register(laptop, newEmail());

        Page page = openWorkspace(laptop);
        page.getByTestId("btn-user-menu").click();
        assertThat(page.getByTestId("user-timezone-select")).hasValue("Asia/Ho_Chi_Minh");
        page.getByTestId("user-timezone-select").selectOption("Europe/Paris");

        assertThat(page.getByTestId("gcal-snackbar")).containsText("Europe/Paris");
        assertEquals(me(laptop).path("user").path("timeZone").asText(), "Europe/Paris");
    }

    /** Giống BaseUiTest: ưu tiên Chrome đã cài, không có thì dùng Chromium đi kèm Playwright. */
    private Browser launchBrowser() {
        boolean headless = Boolean.getBoolean("headless");
        try {
            return playwright
                    .chromium()
                    .launch(new BrowserType.LaunchOptions()
                            .setHeadless(headless)
                            .setChannel("chrome"));
        } catch (RuntimeException chromeNotInstalled) {
            return playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(headless));
        }
    }

    private Page openWorkspace(BrowserContext ctx) {
        Page page = ctx.newPage();
        page.setDefaultTimeout(10_000);
        page.navigate(baseUrl);
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();
        return page;
    }

    private static String newEmail() {
        return "arch11-" + ProcessHandle.current().pid() + "-" + COUNTER.incrementAndGet() + "@example.com";
    }

    private void register(BrowserContext ctx, String email) {
        APIResponse res = ctx.request()
                .post(
                        baseUrl + "/api/v1/auth/register",
                        RequestOptions.create()
                                .setData(Map.of(
                                        "fullName", "Người Kiểm Thử",
                                        "email", email,
                                        "password", "matkhau-an-toan-123",
                                        "timeZone", "Asia/Ho_Chi_Minh")));
        assertEquals(res.status(), 201, res.text());
    }

    private void login(BrowserContext ctx, String email) {
        APIResponse res = ctx.request()
                .post(
                        baseUrl + "/api/v1/auth/login",
                        RequestOptions.create().setData(Map.of("email", email, "password", "matkhau-an-toan-123")));
        assertEquals(res.status(), 200, res.text());
    }

    private JsonNode me(BrowserContext ctx) throws IOException {
        return JSON.readTree(ctx.request().get(baseUrl + "/api/v1/auth/me").text());
    }
}
