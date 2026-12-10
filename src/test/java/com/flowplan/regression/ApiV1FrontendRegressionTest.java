package com.flowplan.regression;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.flowplan.BaseUiTest;
import com.flowplan.schedule.domain.CalendarItem;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.testng.annotations.Test;

/**
 * ARCH-11 phần 1: giao diện chỉ gọi API {@code /api/v1}, các luồng chính vẫn chạy với dữ liệu kiểu v1. Tách riêng khỏi
 * bộ test môn Kiểm thử nâng cao.
 *
 * <p>Giờ giả lập của BaseUiTest: Thứ Ba 01/12/2026; {@code evt-1} lặp hằng tuần lúc 09:00.
 */
public class ApiV1FrontendRegressionTest extends BaseUiTest {

    @Test(description = "ARCH-11: tải trang, Gõ nhanh, Time DNA, khe rảnh, xóa một buổi và hoàn tác đều qua /api/v1")
    public void mainFlowsUseOnlyApiV1() {
        List<String> apiPaths = new CopyOnWriteArrayList<>();
        page.onRequest(req -> {
            String path = URI.create(req.url()).getPath();
            if (path.startsWith("/api/")) {
                apiPaths.add(req.method() + " " + path);
            }
        });
        page.reload();
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();

        eventById("evt-1").first().click();
        page.locator("#btn-popover-skip-occ").click();
        assertThat(eventById("evt-1")).hasCount(0);
        page.locator("#btn-snackbar-undo").click();
        assertThat(eventById("evt-1").first()).isVisible();

        page.getByTestId("btn-open-magic").click();
        page.getByTestId("magic-schedule-input").fill("Gặp An thứ 4 15h");
        assertThat(page.getByTestId("magic-parsed-preview")).containsText("Gặp An");
        page.getByTestId("btn-magic-submit").click();
        assertThat(eventCard("Gặp An")).isVisible();

        page.getByTestId("btn-toggle-insights").click();
        assertThat(page.getByText("Tổng giờ đã xếp trong tuần").first()).isVisible();
        page.getByTestId("insights-tab-slots").click();
        assertThat(page.locator("[data-testid^='free-slot-item-']").first()).isVisible();

        assertFalse(apiPaths.isEmpty(), "giao diện phải gọi API");
        List<String> legacy = apiPaths.stream()
                .filter(p -> !p.substring(p.indexOf(' ') + 1).startsWith("/api/v1/"))
                .toList();
        assertTrue(legacy.isEmpty(), "còn gọi API cũ: " + legacy);
    }

    @Test(description = "ARCH-11: sửa sự kiện đã bị đổi ở nơi khác thì báo xung đột (409), không ghi đè")
    public void staleEditShowsConflict() {
        eventById("evt-1").first().click();
        page.getByTestId("btn-popover-edit").click();
        page.getByTestId("gcal-modal-title").fill("Bản sửa từ trình duyệt");

        CalendarItem elsewhere = scheduleService.getItemOrThrow("evt-1");
        elsewhere.setTitle("Bản sửa từ thiết bị khác");
        elsewhere.setVersion(null);
        scheduleService.updateItem("evt-1", elsewhere);

        page.getByTestId("btn-gcal-save").click();

        assertThat(page.getByTestId("gcal-modal-error")).containsText("sửa ở nơi khác");
        assertTrue(scheduleService.getItemOrThrow("evt-1").getTitle().equals("Bản sửa từ thiết bị khác"));
    }
}
