package com.flowplan;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.flowplan.config.AppContext;
import com.flowplan.service.ScheduleService;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Mouse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import java.lang.reflect.Method;
import java.util.List;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;

/**
 * Nền chung cho các bộ test: khởi động server (bộ nhớ trong), mở trình duyệt,
 * nạp lại dữ liệu mẫu trước mỗi test và dọn dẹp sau cùng.
 *
 * <p>Quy ước: test có tên kết thúc bằng {@code Unit} là unit test, gọi thẳng service,
 * không mở trình duyệt. Các test còn lại là test tự động trên giao diện (Playwright).
 *
 * <p>Tùy chọn khi chạy:
 * <ul>
 *   <li>Mặc định: mở Chrome thật, chạy chậm 2 giây mỗi thao tác để trình diễn.</li>
 *   <li>{@code mvn test -Dheadless=true}: chạy ẩn, không làm chậm (dùng cho CI).</li>
 *   <li>{@code -DslowMo=500}: đổi độ trễ mỗi thao tác (mili giây).</li>
 * </ul>
 */
public abstract class BaseUiTest {

    /** Mốc "bây giờ" cố định để kết quả test không phụ thuộc ngày chạy. */
    private static final String TEST_NOW = "2026-12-01T08:30:00";

    private static final boolean HEADLESS = Boolean.getBoolean("headless");
    private static final int SLOW_MO_MS = Integer.getInteger("slowMo", HEADLESS ? 0 : 2000);

    private FlowPlanServer server;
    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private String baseUrl;

    protected ScheduleService scheduleService;
    protected Page page;

    @BeforeClass
    public void startServerAndBrowser() throws Exception {
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(0, null);
        scheduleService = AppContext.getInstance().getScheduleService();
        playwright = Playwright.create();
        browser = launchBrowser();
    }

    @BeforeMethod
    public void openApp(Method method) {
        scheduleService.resetDemoData();
        if (method.getName().endsWith("Unit")) {
            return;
        }
        Browser.NewContextOptions options = new Browser.NewContextOptions();
        if (HEADLESS) {
            options.setViewportSize(1440, 900);
        } else {
            options.setViewportSize(null); // dùng kích thước cửa sổ đã phóng to
        }
        context = browser.newContext(options);
        context.addInitScript("window.__FLOWPLAN_TEST_NOW__ = '" + TEST_NOW + "';");
        page = context.newPage();
        page.setDefaultTimeout(10_000);
        page.navigate(baseUrl);
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();
    }

    @AfterMethod(alwaysRun = true)
    public void closePage() {
        if (context != null) {
            context.close();
            context = null;
        }
    }

    @AfterClass(alwaysRun = true)
    public void stopServerAndBrowser() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
        if (server != null) {
            server.stop();
        }
    }

    // ----- Hàm tiện ích dùng chung cho các test giao diện -----

    /** Thẻ sự kiện đầu tiên trên lịch có chứa đoạn chữ cho trước. */
    protected Locator eventCard(String text) {
        return page.locator("[data-gcal-event='true']", new Page.LocatorOptions().setHasText(text))
                .first();
    }

    /** Thẻ sự kiện theo id dữ liệu mẫu, ví dụ {@code evt-4}. */
    protected Locator eventById(String id) {
        return page.getByTestId("gcal-event-" + id);
    }

    /** Nút trong một vùng, tìm theo chữ hiển thị trên nút. */
    protected static Locator button(Locator scope, String name) {
        return scope.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name));
    }

    /** Nhấn giữ chuột tại điểm đầu, kéo tới điểm cuối rồi thả. */
    protected void drag(double fromX, double fromY, double toX, double toY) {
        page.mouse().move(fromX, fromY);
        page.mouse().down();
        page.mouse().move(toX, toY, new Mouse.MoveOptions().setSteps(10));
        page.mouse().up();
    }

    private Browser launchBrowser() {
        try {
            return playwright.chromium().launch(launchOptions().setChannel("chrome"));
        } catch (RuntimeException chromeNotInstalled) {
            // Máy không có Chrome: dùng Chromium đi kèm Playwright
            return playwright.chromium().launch(launchOptions());
        }
    }

    private static BrowserType.LaunchOptions launchOptions() {
        return new BrowserType.LaunchOptions()
                .setHeadless(HEADLESS)
                .setSlowMo(SLOW_MO_MS)
                .setArgs(List.of("--start-maximized"));
    }
}
