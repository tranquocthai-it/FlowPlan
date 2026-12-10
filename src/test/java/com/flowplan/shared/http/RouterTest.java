package com.flowplan.shared.http;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.util.Map;
import java.util.Set;
import org.testng.annotations.Test;

/** ARCH-05: router khai báo khớp đường dẫn, lấy tham số, phân biệt 404 và 405. */
public class RouterTest {

    private static final RouteHandler NOOP = ctx -> {};

    private final Router router = new Router()
            .get("/events", NOOP)
            .post("/events/reset", NOOP)
            .get("/events/{id}", NOOP)
            .delete("/events/{id}", NOOP)
            .post("/events/{id}/move", NOOP);

    @Test(description = "ARCH-05: lấy tham số đường dẫn, bỏ qua dấu / thừa")
    public void bindsPathParams() {
        Router.Found found = (Router.Found) router.match("POST", "/events/evt-1/move/");
        assertEquals(found.route().path(), "/events/{id}/move");
        assertEquals(found.pathParams(), Map.of("id", "evt-1"));
    }

    @Test(description = "ARCH-05: route khai báo trước được ưu tiên (reset không bị hiểu là id)")
    public void firstDeclaredRouteWins() {
        Router.Found found = (Router.Found) router.match("POST", "/events/reset");
        assertEquals(found.route().path(), "/events/reset");
    }

    @Test(description = "ARCH-05: đúng đường dẫn sai phương thức là 405 kèm danh sách phương thức hợp lệ")
    public void wrongMethodIsMethodNotAllowed() {
        Router.Match match = router.match("PUT", "/events/evt-1");
        assertTrue(match instanceof Router.MethodNotAllowed, String.valueOf(match));
        assertEquals(((Router.MethodNotAllowed) match).allowed(), Set.of("DELETE", "GET"));
    }

    @Test(description = "ARCH-05: đường dẫn không khai báo là 404")
    public void unknownPathIsNotFound() {
        assertTrue(router.match("GET", "/events/evt-1/unknown") instanceof Router.NotFound);
        assertTrue(router.match("GET", "/") instanceof Router.NotFound);
    }
}
