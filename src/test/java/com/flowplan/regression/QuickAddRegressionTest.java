package com.flowplan.regression;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertFalse;

import com.flowplan.BaseUiTest;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.BoundingBox;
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

    @Test(description = "BUG-02: Gõ nhanh gợi ý bộ lịch theo nội dung, người dùng chọn tay thì giữ lựa chọn")
    public void suggestsCalendarFromSentence() {
        page.getByTestId("btn-open-magic").click();
        Locator input = page.getByTestId("magic-schedule-input");

        input.fill("Họp review sprint thứ 4 10h");
        assertThat(page.locator("#magic-cal-select")).hasValue("cal-work");

        input.fill("Ôn tập SOF3033 thứ 4 10h");
        assertThat(page.locator("#magic-cal-select")).hasValue("cal-study");
    }

    @Test(description = "BUG-03: sự kiện tạo bằng Gõ nhanh không còn mô tả tự sinh")
    public void quickAddDoesNotGenerateDescription() {
        page.getByTestId("btn-open-magic").click();
        page.getByTestId("magic-schedule-input").fill("Gặp An thứ 4 15h");
        assertThat(page.getByTestId("magic-parsed-preview")).containsText("Gặp An");
        page.getByTestId("btn-magic-submit").click();

        assertThat(eventCard("Gặp An")).isVisible();
        assertThat(page.getByText("Tạo nhanh từ câu lệnh")).hasCount(0);
    }

    @Test(description = "BUG-04: ô chọn bộ lịch không đè lên các chip ngày / giờ / lặp")
    public void calendarSelectDoesNotOverlapChips() {
        page.getByTestId("btn-open-magic").click();
        page.getByTestId("magic-schedule-input")
                .fill("Ôn tập kiểm thử nâng cao SOF3033 nhóm 5 hàng tuần thứ 3 14h-15h30 tại Thư viện tầng 3");
        assertThat(page.getByTestId("magic-parsed-preview")).containsText("Hằng tuần");

        BoundingBox select =
                page.locator(".magic-preview-box .fp-select-trigger").boundingBox();
        for (BoundingBox chip : page.locator(".magic-preview-box .chip-row .info-chip").all().stream()
                .map(Locator::boundingBox)
                .toList()) {
            boolean overlaps = select.x < chip.x + chip.width
                    && chip.x < select.x + select.width
                    && select.y < chip.y + chip.height
                    && chip.y < select.y + select.height;
            assertFalse(overlaps, "ô chọn bộ lịch đè lên chip");
        }
    }
}
