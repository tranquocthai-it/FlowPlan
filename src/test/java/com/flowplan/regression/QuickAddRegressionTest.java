package com.flowplan.regression;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.flowplan.BaseUiTest;
import org.testng.annotations.Test;

/**
 * Test hồi quy giao diện cho lỗi Gõ nhanh. Tách riêng khỏi bộ test môn Kiểm thử nâng cao.
 *
 * <p>Giờ giả lập của BaseUiTest: Thứ Ba 01/12/2026.
 */
public class QuickAddRegressionTest extends BaseUiTest {

    @Test(description = "BUG-01: đang xem tuần sau, gõ 'thứ 4' vẫn ra Thứ Tư tuần này")
    public void weekdayAnchorsToTodayWhileViewingNextWeek() {
        page.locator("#btn-next-period").click();

        page.getByTestId("btn-open-magic").click();
        page.getByTestId("magic-schedule-input").fill("Họp 1:1 thứ 4 10h");

        assertThat(page.getByTestId("magic-parsed-preview")).containsText("2026-12-02");
    }
}
