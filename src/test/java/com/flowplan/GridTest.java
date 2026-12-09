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
import com.microsoft.playwright.options.BoundingBox;
import java.lang.reflect.Method;
import java.util.List;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class GridTest {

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

    @Test(priority = 1, description = "TC-GRID-01")
    public void tcGrid01_dragCreateOnEmptySlot() {
        Locator col = page.getByTestId("timegrid-col-2026-12-03");
        BoundingBox box = col.boundingBox();
        double startX = box.x + box.width / 2.0;
        double startY = box.y + 296;

        page.mouse().move(startX, startY);
        page.mouse().down();
        page.mouse().move(startX, startY + 74, new Mouse.MoveOptions().setSteps(10));
        page.mouse().up();

        assertThat(page.getByTestId("gcal-event-modal")).isVisible();
        assertThat(page.getByTestId("gcal-modal-start-date")).hasValue("2026-12-03");

        page.getByTestId("gcal-modal-title").fill("Thiết kế giao diện");
        page.getByTestId("btn-gcal-save").click();
        assertThat(page.getByTestId("gcal-event-modal")).isHidden();

        assertThat(
                col.locator("[data-gcal-event='true']", new Locator.LocatorOptions().setHasText("Thiết kế giao diện")))
                .isVisible();
    }

    @Test(priority = 2, description = "TC-GRID-02")
    public void tcGrid02_dragMoveEventToAnotherColumn() {
        Locator card = page.getByTestId("gcal-event-evt-4").first();
        card.scrollIntoViewIfNeeded();
        Locator targetCol = page.getByTestId("timegrid-col-2026-12-03");

        BoundingBox cardBox = card.boundingBox();
        BoundingBox targetBox = targetCol.boundingBox();

        page.mouse().move(cardBox.x + cardBox.width / 2.0, cardBox.y + 18);
        page.mouse().down();
        page.mouse().move(targetBox.x + targetBox.width / 2.0, cardBox.y + 92, new Mouse.MoveOptions().setSteps(12));
        page.mouse().up();

        assertThat(page.getByTestId("gcal-snackbar")).containsText("Đã cập nhật lịch");
        assertThat(targetCol.getByTestId("gcal-event-evt-4")).isVisible();

        page.reload();
        assertThat(page.getByTestId("timegrid-col-2026-12-03").getByTestId("gcal-event-evt-4")).isVisible();
    }

    @Test(priority = 3, description = "TC-GRID-04")
    public void tcGrid04_switchAllFiveCalendarViews() {
        assertThat(page.locator("[data-testid^='view-opt-']")).hasCount(5);

        page.getByTestId("view-opt-day").click();
        assertThat(page.getByTestId("gcal-timegrid-day")).isVisible();

        page.getByTestId("view-opt-month").click();
        assertThat(page.getByTestId("gcal-month-view")).isVisible();

        page.getByTestId("view-opt-year").click();
        assertThat(page.getByTestId("gcal-year-view")).isVisible();

        page.getByTestId("view-opt-schedule").click();
        assertThat(page.getByTestId("gcal-schedule-view")).isVisible();

        page.getByTestId("view-opt-week").click();
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();
    }

    @Test(priority = 4, description = "TC-GRID-09")
    public void tcGrid09_searchNonExistentAndSpecialCharsUnit() {
        Assert.assertTrue(scheduleService.listItems("xyz999abc").isEmpty());
        Assert.assertTrue(scheduleService.listItems("@#$%^&*()").isEmpty());
    }

    @Test(priority = 5, description = "TC-GRID-10")
    public void tcGrid10_toggleCalendarVisibility() {
        assertThat(page.getByTestId("gcal-event-evt-3").first()).isVisible();

        page.getByTestId("cal-toggle-cal-study").click();
        assertThat(page.getByTestId("gcal-event-evt-3")).hasCount(0);

        page.getByTestId("cal-toggle-cal-study").click();
        assertThat(page.getByTestId("gcal-event-evt-3").first()).isVisible();
    }
}
