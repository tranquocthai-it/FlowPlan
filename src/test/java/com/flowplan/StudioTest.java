package com.flowplan;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.flowplan.assistant.domain.WeeklyTimeDna;
import com.flowplan.config.AppContext;
import com.microsoft.playwright.Locator;
import org.testng.Assert;
import org.testng.annotations.Test;

/** Chức năng Studio: Phòng Tập Trung, chế độ Zen, Weekly Time DNA, gợi ý khung giờ trống. */
public class StudioTest extends BaseUiTest {

    @Test(priority = 1, description = "TC-STUDIO-01")
    public void tcStudio01_focusRoomTimerLifecycle() {
        Locator room = openFocusRoom();
        assertThat(page.getByTestId("focus-room-3d-canvas")).isVisible();

        button(room, "Nghỉ 5p").click();
        assertThat(room).containsText("05:00");

        Locator playBtn = page.getByTestId("btn-focus-play-toggle");
        playBtn.click();
        assertThat(playBtn).containsText("Tạm dừng");
        page.waitForTimeout(2200); // chờ đồng hồ chạy qua ít nhất 1 giây
        assertThat(room).not().containsText("05:00");

        playBtn.click();
        assertThat(playBtn).containsText("Bắt đầu tập trung");

        room.getByTitle("Đặt lại đồng hồ").click();
        assertThat(room).containsText("05:00");
    }

    @Test(priority = 2, description = "TC-STUDIO-02")
    public void tcStudio02_openFocusRoomFromCalendarEvent() {
        eventById("evt-1").first().click();
        assertThat(page.getByTestId("gcal-event-popover")).isVisible();

        page.getByTestId("btn-popover-focus").click();
        Locator room = page.getByTestId("deep-focus-room");
        assertThat(room).containsText("Sprint Review — Thiết kế sản phẩm");
        assertThat(room).containsText("90:00");
    }

    @Test(priority = 3, description = "TC-STUDIO-05")
    public void tcStudio05_toggleZenMode() {
        openFocusRoom();
        Locator rainSound = page.getByTestId("soundscape-rain");
        Locator zenToggle = page.getByTestId("btn-toggle-zen");
        assertThat(rainSound).isVisible();

        zenToggle.click();
        assertThat(rainSound).hasCount(0);

        zenToggle.click();
        assertThat(rainSound).isVisible();
    }

    @Test(priority = 4, description = "TC-STUDIO-06")
    public void tcStudio06_weeklyTimeDnaUnit() {
        WeeklyTimeDna dna = AppContext.getInstance()
                .getSmartSchedulerService()
                .analyzeWeeklyTimeDna(scheduleService.listItems(null), scheduleService.listCalendars(), "2026-12-01");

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
        page.getByTestId("insights-tab-slots").click();
        button(drawer, "1.5g").click();
        button(drawer, "Chiều").click();

        button(page.getByTestId("free-slot-item-0"), "Đặt lịch").click();
        assertThat(page.getByTestId("gcal-event-modal")).isVisible();
        page.getByTestId("gcal-modal-title").fill("Tự học React nâng cao");
        page.getByTestId("btn-gcal-save").click();

        assertThat(page.getByTestId("gcal-event-modal")).isHidden();
        assertThat(eventCard("Tự học React nâng cao")).isVisible();
    }

    /** Mở Phòng Tập Trung từ thanh bên và trả về khung phòng. */
    private Locator openFocusRoom() {
        page.getByTestId("btn-sidebar-focus-room").click();
        Locator room = page.getByTestId("deep-focus-room");
        assertThat(room).isVisible();
        return room;
    }
}
