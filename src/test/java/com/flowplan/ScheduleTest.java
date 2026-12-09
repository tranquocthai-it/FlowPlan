package com.flowplan;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.flowplan.config.AppContext;
import com.flowplan.model.CalendarItem;
import com.flowplan.service.ScheduleService;
import com.flowplan.service.ValidationException;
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

public class ScheduleTest {

    private FlowPlanServer server;
    private ScheduleService scheduleService;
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

    @Test(priority = 1, description = "TC-SCHEDULE-01")
    public void tcSchedule01_createValidEventAndPersist() {
        page.getByTestId("btn-gcal-create").click();
        page.getByTestId("btn-create-event").click();
        assertThat(page.getByTestId("gcal-event-modal")).isVisible();

        page.getByTestId("gcal-modal-title").fill("Họp nhóm ASM");
        page.getByTestId("gcal-modal-start-date").fill("2026-12-01");
        page.getByTestId("gcal-modal-end-date").fill("2026-12-01");
        page.getByTestId("gcal-modal-start-time").fill("08:00");
        page.getByTestId("gcal-modal-end-time").fill("09:30");
        page.getByTestId("gcal-modal-location").fill("Phòng họp B1");
        page.getByTestId("gcal-modal-calendar").selectOption("cal-work");
        page.getByTestId("gcal-modal-description").fill("Chuẩn bị slide thuyết trình");
        page.getByTestId("btn-gcal-save").click();

        assertThat(page.getByTestId("gcal-event-modal")).isHidden();

        Locator card = page.locator("[data-gcal-event='true']", new Page.LocatorOptions().setHasText("Họp nhóm ASM"))
                .first();
        assertThat(card).isVisible();
        assertThat(card).containsText("08:00 – 09:30");
        assertThat(card).containsText("Phòng họp B1");

        page.reload();
        assertThat(
                page.locator("[data-gcal-event='true']", new Page.LocatorOptions().setHasText("Họp nhóm ASM")).first())
                .isVisible();
    }

    @Test(priority = 2, description = "TC-SCHEDULE-02")
    public void tcSchedule02_blockBlankTitleUnit() {
        CalendarItem draft = new CalendarItem();
        draft.setKind("event");
        draft.setTitle("     ");
        draft.setCalendarId("cal-work");
        draft.setStartDate("2026-12-01");
        draft.setEndDate("2026-12-01");
        draft.setStartTime("08:00");
        draft.setEndTime("09:00");

        Assert.assertThrows(ValidationException.class, () -> scheduleService.createItem(draft));
    }

    @Test(priority = 3, description = "TC-SCHEDULE-03")
    public void tcSchedule03_quickAddVietnameseSchedule() {
        page.getByTestId("btn-open-magic").click();
        assertThat(page.getByTestId("magic-schedule-modal")).isVisible();

        page.getByTestId("magic-schedule-input").fill("Ôn tập SOF3033 ngày mai 13h30-15h tại Thư viện lặp hàng tuần");

        Locator preview = page.getByTestId("magic-parsed-preview");
        assertThat(preview).isVisible();
        assertThat(preview).containsText("Ôn tập SOF3033");
        assertThat(preview).containsText("13:30 – 15:00");
        assertThat(preview).containsText("Thư viện");

        page.getByTestId("btn-magic-submit").click();
        assertThat(page.getByTestId("magic-schedule-modal")).isHidden();
        assertThat(page.locator("[data-gcal-event='true']", new Page.LocatorOptions().setHasText("Ôn tập SOF3033"))
                .first()).isVisible();
    }

    @Test(priority = 4, description = "TC-SCHEDULE-08")
    public void tcSchedule08_deleteEventAndUndo() {
        page.getByTestId("gcal-event-evt-5").first().click();
        page.getByTestId("btn-popover-delete").click();

        assertThat(page.getByTestId("gcal-event-evt-5")).hasCount(0);
        Locator snackbar = page.getByTestId("gcal-snackbar");
        assertThat(snackbar).isVisible();

        snackbar.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Hoàn tác")).click();
        assertThat(page.getByTestId("gcal-event-evt-5").first()).isVisible();
    }

    @Test(priority = 5, description = "TC-SCHEDULE-09")
    public void tcSchedule09_toggleTaskCompleteAndSyncBoard() {
        Locator taskCard = page.getByTestId("gcal-event-evt-4").first();
        assertThat(taskCard).isVisible();
        taskCard.getByTitle("Đánh dấu hoàn thành").click();
        assertThat(taskCard.locator(".line-through")).isVisible();

        page.getByTestId("switch-tasks-app").click();
        Locator board = page.getByTestId("gcal-tasks-board");
        assertThat(board).isVisible();
        assertThat(board).containsText("Đã hoàn thành (1)");
        assertThat(board).containsText("Nộp báo cáo kiểm thử ASM 1");
    }
}
