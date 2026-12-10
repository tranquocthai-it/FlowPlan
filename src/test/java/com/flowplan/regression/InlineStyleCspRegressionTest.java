package com.flowplan.regression;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.flowplan.BaseUiTest;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Route;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.testng.annotations.Test;

/**
 * TECH-03: giao diện không dùng thuộc tính {@code style="..."} trong HTML sinh từ JS, nên CSP bỏ được
 * {@code 'unsafe-inline'} ở {@code style-src}. Style động (màu bộ lịch, vị trí thẻ sự kiện) đặt qua CSSOM.
 *
 * <p>Test ép CSP của trang về bản không có {@code 'unsafe-inline'} (giống server sau TECH-03), đi qua các màn hình rồi
 * kiểm tra trình duyệt không chặn style nào và không còn thuộc tính style tạm chưa được áp.
 */
public class InlineStyleCspRegressionTest extends BaseUiTest {

    private static final String COLLECT_VIOLATIONS = "window.__cspViolations = [];"
            + "document.addEventListener('securitypolicyviolation', e => window.__cspViolations.push("
            + "e.violatedDirective + ' ' + (e.sourceFile || '') + ':' + e.lineNumber + ' ' + (e.sample || '')));";

    @Test(description = "TECH-03: server gửi CSP style-src không có 'unsafe-inline'")
    public void serverCspHasNoUnsafeInlineStyles() throws Exception {
        HttpResponse<String> resp = HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(URI.create(appRoot())).build(), HttpResponse.BodyHandlers.ofString());
        String csp = resp.headers().firstValue("Content-Security-Policy").orElse("");
        String styleSrc = directive(csp, "style-src");
        assertFalse(styleSrc.isEmpty(), csp);
        assertFalse(styleSrc.contains("'unsafe-inline'"), styleSrc);
    }

    @Test(description = "TECH-03: mọi màn hình chính chạy dưới CSP không 'unsafe-inline', style động vẫn áp")
    public void screensRenderWithoutInlineStyleAttributes() {
        page.context().addInitScript(COLLECT_VIOLATIONS);
        page.route(appRoot(), this::withStrictCsp);
        page.reload();
        assertThat(page.getByTestId("gcal-timegrid-week")).isVisible();

        // Thẻ sự kiện có vị trí và màu đặt bằng CSSOM
        String top = (String) eventById("evt-4").first().evaluate("el => getComputedStyle(el).top");
        assertFalse("auto".equals(top) || "0px".equals(top), "thẻ sự kiện mất vị trí: " + top);

        eventById("evt-4").first().click();
        assertThat(page.getByTestId("gcal-event-popover")).isVisible();
        page.getByTestId("btn-popover-edit").click();
        assertThat(page.getByTestId("gcal-event-modal")).isVisible();
        page.keyboard().press("Escape");

        for (String[] view : new String[][] {
            {"day", "gcal-timegrid-day"},
            {"month", "gcal-month-view"},
            {"year", "gcal-year-view"},
            {"schedule", "gcal-schedule-view"},
            {"week", "gcal-timegrid-week"}
        }) {
            page.getByTestId("view-opt-" + view[0]).click();
            assertThat(page.getByTestId(view[1])).isVisible();
            assertNoPendingDynamicStyles(view[0]);
        }

        page.getByTestId("switch-tasks-app").click();
        assertThat(page.getByTestId("gcal-tasks-board")).isVisible();
        assertNoPendingDynamicStyles("tasks");
        page.getByTestId("switch-tasks-app").click();

        page.getByTestId("btn-open-search").click();
        page.getByTestId("gcal-search-input").fill("Họp");
        assertThat(page.getByTestId("gcal-search-results")).isVisible();
        assertNoPendingDynamicStyles("search");
        page.keyboard().press("Escape");

        page.getByTestId("btn-open-magic").click();
        page.getByTestId("magic-schedule-input").fill("Họp nhóm 9h sáng mai tại phòng 2");
        assertThat(page.getByTestId("magic-parsed-preview")).isVisible();
        assertNoPendingDynamicStyles("quick add");
        page.keyboard().press("Escape");

        page.getByTestId("btn-toggle-insights").click();
        assertThat(page.getByTestId("time-insights-drawer")).isVisible();
        page.getByTestId("insights-tab-slots").click();
        page.getByTestId("insights-tab-dna").click();
        assertNoPendingDynamicStyles("insights");
        page.getByTestId("btn-toggle-insights").click();

        page.getByTestId("btn-add-calendar").click();
        assertThat(page.getByTestId("input-new-cal-name")).isVisible();
        page.keyboard().press("Escape");

        page.getByTestId("btn-sidebar-focus-room").click();
        assertThat(page.getByTestId("deep-focus-room")).isVisible();
        assertNoPendingDynamicStyles("focus room");
        page.getByTestId("btn-close-focus-room").click();

        page.waitForTimeout(300);
        @SuppressWarnings("unchecked")
        List<String> violations = (List<String>) page.evaluate("() => window.__cspViolations");
        assertEquals(violations, List.of(), "CSP chặn style inline");
    }

    private void assertNoPendingDynamicStyles(String screen) {
        Object pending = page.evaluate(
                "() => [...document.querySelectorAll('[data-dyn]')].map(e => e.outerHTML" + ".slice(0, 120))");
        assertEquals(pending, List.of(), "còn style động chưa áp ở " + screen);
    }

    private void withStrictCsp(Route route) {
        APIResponse original = route.fetch();
        Map<String, String> headers = new HashMap<>(original.headers());
        String csp = headers.getOrDefault("content-security-policy", "");
        assertTrue(csp.contains("style-src"), csp);
        headers.put("content-security-policy", csp.replace(" 'unsafe-inline'", ""));
        route.fulfill(new Route.FulfillOptions().setResponse(original).setHeaders(headers));
    }

    private String appRoot() {
        return URI.create(page.url()).resolve("/").toString();
    }

    private static String directive(String csp, String name) {
        for (String part : csp.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith(name + " ")) {
                return trimmed;
            }
        }
        return "";
    }
}
