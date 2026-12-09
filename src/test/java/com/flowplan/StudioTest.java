package com.flowplan;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.flowplan.config.AppContext;
import com.flowplan.model.WeeklyTimeDna;
import com.flowplan.service.ScheduleService;
import com.flowplan.service.SmartSchedulerService;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import java.lang.reflect.Method;
import java.util.List;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class StudioTest {

    private FlowPlanServer server;
    private ScheduleService scheduleService;
    private SmartSchedulerService smartService;
    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;
    private String baseUrl;

    @BeforeClass
    public void setUpClass() throws Exception {
        server = new FlowPlanServer();
        baseUrl = "http://localhost:" + server.start(0, null);
        scheduleService = AppContext.getInstance().getScheduleService();
        smartService = AppContext.getInstance().getSmartSchedulerService();
        playwright = Playwright.create();
        try {
            browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions().setChannel("chrome").setHeadless(false).setSlowMo(2000)
                            .setArgs(List.of("--start-maximized")));
        } catch (RuntimeException e) {
            browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions().setHeadless(false).setSlowMo(1000)
                            .setArgs(List.of("--start-maximized")));
        }
    }

    @BeforeMethod
    public void setUpMethod(Method method) {
        scheduleService.resetDemoData();
        if (method.getName().endsWith("Unit")) {
            return;
        }
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(null));
        context.addInitScript("window.__FLOWPLAN_TEST_NOW__ = '2026-12-01T08:30:00';");
        page = context.newPage();
        page.setDefaultTimeout(10_000);
        page.navigate(baseUrl);
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();
    }

    @AfterMethod
    public void tearDownMethod() {
        if (context != null) {
            context.close();
            context = null;
        }
    }

    @AfterClass
    public void tearDownClass() {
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

    @Test(priority = 1, description = "TC-STUDIO-01")
    public void tcStudio01_focusRoomTimerLifecycle() {
        page.getByTestId("btn-sidebar-focus-room").click();
        Locator room = page.getByTestId("deep-focus-room");
        assertThat(room).isVisible();
        assertThat(page.getByTestId("focus-room-3d-canvas")).isVisible();

        room.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Nghỉ 5p")).click();
        assertThat(room).containsText("05:00");

        Locator playBtn = page.getByTestId("btn-focus-play-toggle");
        playBtn.click();
        assertThat(playBtn).containsText("Tạm dừng");

        page.waitForTimeout(2200);
        assertThat(room).not().containsText("05:00");

        playBtn.click();
        assertThat(playBtn).containsText("Bắt đầu tập trung");

        room.getByTitle("Đặt lại đồng hồ").click();
        assertThat(room).containsText("05:00");
    }

    @Test(priority = 2, description = "TC-STUDIO-02")
    public void tcStudio02_openFocusRoomFromCalendarEvent() {
        page.getByTestId("gcal-event-evt-1").first().click();
        assertThat(page.getByTestId("gcal-event-popover")).isVisible();

        page.getByTestId("btn-popover-focus").click();
        Locator room = page.getByTestId("deep-focus-room");
        assertThat(room).isVisible();
        assertThat(room).containsText("Sprint Review — Thiết kế sản phẩm");
        assertThat(room).containsText("90:00");
    }

    @Test(priority = 3, description = "TC-STUDIO-05")
    public void tcStudio05_toggleZenMode() {
        page.getByTestId("btn-sidebar-focus-room").click();
        assertThat(page.getByTestId("soundscape-rain")).isVisible();

        page.getByTestId("btn-toggle-zen").click();
        assertThat(page.getByTestId("soundscape-rain")).hasCount(0);

        page.getByTestId("btn-toggle-zen").click();
        assertThat(page.getByTestId("soundscape-rain")).isVisible();
    }

    @Test(priority = 4, description = "TC-STUDIO-06")
    public void tcStudio06_weeklyTimeDnaUnit() {
        WeeklyTimeDna dna = smartService.analyzeWeeklyTimeDna(
                scheduleService.listItems(null),
                scheduleService.listCalendars(),
                "2026-12-01");
        Assert.assertEquals(dna.getWeekStart(), "2026-11-30");
        Assert.assertEquals(dna.getWeekEnd(), "2026-12-06");
        Assert.assertTrue(dna.getTotalMinutes() > 0);
        Assert.assertNotNull(dna.getBusiestDay());
        Assert.assertFalse(dna.getByCalendar().isEmpty());
    }

    @Test(priority = 5, description = "TC-STUDIO-08")
    public void tcStudio08_filterFreeSlotsAndBookDirectly() {
        page.getByTestId("btn-toggle-insights").click();
        Locator drawer = page.getByTestId("time-insights-drawer");
        assertThat(drawer).isVisible();

        page.getByTestId("insights-tab-slots").click();
        drawer.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("1.5g")).click();
        drawer.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Chiều")).click();

        Locator firstSlot = page.getByTestId("free-slot-item-0");
        assertThat(firstSlot).isVisible();
        firstSlot.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Đặt lịch")).click();

        assertThat(page.getByTestId("gcal-event-modal")).isVisible();
        page.getByTestId("gcal-modal-title").fill("Tự học React nâng cao");
        page.getByTestId("btn-gcal-save").click();
        assertThat(page.getByTestId("gcal-event-modal")).isHidden();

        assertThat(
                page.locator("[data-gcal-event='true']", new Page.LocatorOptions().setHasText("Tự học React nâng cao"))
                        .first())
                .isVisible();
    }
}
