package com.flowplan.regression;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertTrue;

import com.flowplan.BaseUiTest;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.Test;

/**
 * ARCH-10: Content-Security-Policy không chặn chức năng nào của giao diện.
 *
 * <p>Trình duyệt ghi lỗi console "Refused to …" khi CSP chặn script, style, ảnh hay kết nối. Test mở các màn hình
 * chính và trang /docs, rồi kiểm tra không có lỗi nào như vậy.
 */
public class ContentSecurityPolicyUiTest extends BaseUiTest {

    @Test(description = "ARCH-10: tải trang, mở Gõ nhanh và Insights không bị CSP chặn")
    public void appRunsUnderCsp() {
        List<String> violations = collectCspViolations();
        page.reload();
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();

        page.getByTestId("btn-open-magic").click();
        page.getByTestId("magic-schedule-input").fill("Họp nhóm 9h sáng mai");
        page.keyboard().press("Escape");
        page.getByTestId("btn-toggle-insights").click();
        page.waitForTimeout(500);

        assertTrue(violations.isEmpty(), "CSP chặn: " + violations);
    }

    @Test(description = "ARCH-10: Swagger UI tại /docs chạy được dưới CSP")
    public void docsRunUnderCsp() {
        List<String> violations = collectCspViolations();
        URI app = URI.create(page.url());
        page.navigate(app.resolve("/docs/").toString());
        assertThat(page.locator(".opblock").first()).isVisible();

        assertTrue(violations.isEmpty(), "CSP chặn: " + violations);
    }

    private List<String> collectCspViolations() {
        List<String> violations = new ArrayList<>();
        page.onConsoleMessage(msg -> {
            String text = msg.text();
            if (text.contains("Content Security Policy") || text.startsWith("Refused to")) {
                violations.add(text);
            }
        });
        return violations;
    }
}
