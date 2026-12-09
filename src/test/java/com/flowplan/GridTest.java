package com.flowplan;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.BoundingBox;
import org.testng.Assert;
import org.testng.annotations.Test;

/** Chức năng Lưới lịch: tạo và kéo sự kiện, đổi chế độ xem, tìm kiếm, ẩn/hiện bộ lịch. */
public class GridTest extends BaseUiTest {

    @Test(priority = 1, description = "TC-GRID-01")
    public void tcGrid01_dragCreateOnEmptySlot() {
        Locator col = page.getByTestId("timegrid-col-2026-12-03");
        BoundingBox box = col.boundingBox();
        double x = box.x + box.width / 2;
        double y = box.y + 296;

        drag(x, y, x, y + 74);
        assertThat(page.getByTestId("gcal-event-modal")).isVisible();
        assertThat(page.getByTestId("gcal-modal-start-date")).hasValue("2026-12-03");

        page.getByTestId("gcal-modal-title").fill("Thiết kế giao diện");
        page.getByTestId("btn-gcal-save").click();

        assertThat(page.getByTestId("gcal-event-modal")).isHidden();
        assertThat(col.locator(
                        "[data-gcal-event='true']", new Locator.LocatorOptions().setHasText("Thiết kế giao diện")))
                .isVisible();
    }

    @Test(priority = 2, description = "TC-GRID-02")
    public void tcGrid02_dragMoveEventToAnotherColumn() {
        Locator card = eventById("evt-4").first();
        card.scrollIntoViewIfNeeded();
        Locator targetCol = page.getByTestId("timegrid-col-2026-12-03");
        BoundingBox from = card.boundingBox();
        BoundingBox to = targetCol.boundingBox();

        drag(from.x + from.width / 2, from.y + 18, to.x + to.width / 2, from.y + 92);

        assertThat(page.getByTestId("gcal-snackbar")).containsText("Đã cập nhật lịch");
        assertThat(targetCol.getByTestId("gcal-event-evt-4")).isVisible();

        page.reload();
        assertThat(page.getByTestId("timegrid-col-2026-12-03").getByTestId("gcal-event-evt-4"))
                .isVisible();
    }

    @Test(priority = 3, description = "TC-GRID-04")
    public void tcGrid04_switchAllFiveCalendarViews() {
        assertThat(page.locator("[data-testid^='view-opt-']")).hasCount(5);

        switchView("day", "gcal-timegrid-day");
        switchView("month", "gcal-month-view");
        switchView("year", "gcal-year-view");
        switchView("schedule", "gcal-schedule-view");
        switchView("week", "gcal-timegrid-week");
    }

    @Test(priority = 4, description = "TC-GRID-09")
    public void tcGrid09_searchNonExistentAndSpecialCharsUnit() {
        Assert.assertTrue(scheduleService.listItems("xyz999abc").isEmpty());
        Assert.assertTrue(scheduleService.listItems("@#$%^&*()").isEmpty());
    }

    @Test(priority = 5, description = "TC-GRID-10")
    public void tcGrid10_toggleCalendarVisibility() {
        Locator studyToggle = page.getByTestId("cal-toggle-cal-study");
        assertThat(eventById("evt-3").first()).isVisible();

        studyToggle.click();
        assertThat(eventById("evt-3")).hasCount(0);

        studyToggle.click();
        assertThat(eventById("evt-3").first()).isVisible();
    }

    /** Bấm nút chế độ xem và kiểm tra khung tương ứng hiện ra. */
    private void switchView(String option, String viewTestId) {
        page.getByTestId("view-opt-" + option).click();
        assertThat(page.getByTestId(viewTestId)).isVisible();
    }
}
