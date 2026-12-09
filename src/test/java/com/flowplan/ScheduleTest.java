package com.flowplan;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.flowplan.model.CalendarItem;
import com.flowplan.service.ValidationException;
import com.microsoft.playwright.Locator;
import org.testng.Assert;
import org.testng.annotations.Test;

/** Chức năng Quản lý lịch: tạo sự kiện, kiểm tra dữ liệu, Gõ nhanh tiếng Việt, xóa/hoàn tác, task. */
public class ScheduleTest extends BaseUiTest {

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
        Locator card = eventCard("Họp nhóm ASM");
        assertThat(card).containsText("08:00 – 09:30");
        assertThat(card).containsText("Phòng họp B1");

        page.reload();
        assertThat(eventCard("Họp nhóm ASM")).isVisible();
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

        page.getByTestId("magic-schedule-input")
                .fill("Ôn tập SOF3033 ngày mai 13h30-15h tại Thư viện lặp hàng tuần");

        Locator preview = page.getByTestId("magic-parsed-preview");
        assertThat(preview).containsText("Ôn tập SOF3033");
        assertThat(preview).containsText("13:30 – 15:00");
        assertThat(preview).containsText("Thư viện");

        page.getByTestId("btn-magic-submit").click();
        assertThat(page.getByTestId("magic-schedule-modal")).isHidden();
        assertThat(eventCard("Ôn tập SOF3033")).isVisible();
    }

    @Test(priority = 4, description = "TC-SCHEDULE-08")
    public void tcSchedule08_deleteEventAndUndo() {
        eventById("evt-5").first().click();
        page.getByTestId("btn-popover-delete").click();
        assertThat(eventById("evt-5")).hasCount(0);

        button(page.getByTestId("gcal-snackbar"), "Hoàn tác").click();
        assertThat(eventById("evt-5").first()).isVisible();
    }

    @Test(priority = 5, description = "TC-SCHEDULE-09")
    public void tcSchedule09_toggleTaskCompleteAndSyncBoard() {
        Locator taskCard = eventById("evt-4").first();
        taskCard.getByTitle("Đánh dấu hoàn thành").click();
        assertThat(taskCard.locator(".line-through")).isVisible();

        page.getByTestId("switch-tasks-app").click();
        Locator board = page.getByTestId("gcal-tasks-board");
        assertThat(board).containsText("Đã hoàn thành (1)");
        assertThat(board).containsText("Nộp báo cáo kiểm thử ASM 1");
    }
}
