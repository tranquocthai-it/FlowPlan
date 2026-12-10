package com.flowplan.web.v1;

import com.flowplan.service.ScheduleService;
import com.flowplan.servlet.WorkspaceResolver;
import com.flowplan.web.RouteContext;
import com.flowplan.web.Router;

/** Route {@code /api/v1/calendars}: "Bộ lịch của tôi" (ARCH-05). */
public final class CalendarRoutes {

    private final WorkspaceResolver workspaces;

    public CalendarRoutes(WorkspaceResolver workspaces) {
        this.workspaces = workspaces;
    }

    public void register(Router router) {
        router.get("/calendars", this::list)
                .post("/calendars", this::create)
                .delete("/calendars/{id}", this::delete)
                .put("/calendars/{id}/color", this::changeColor)
                .post("/calendars/{id}/toggle-visibility", this::toggleVisibility);
    }

    private ScheduleService schedule(RouteContext ctx) {
        return workspaces.resolve(ctx.request());
    }

    private void list(RouteContext ctx) throws Exception {
        ctx.ok(schedule(ctx).listCalendars().stream().map(CalendarDto::from).toList());
    }

    private void create(RouteContext ctx) throws Exception {
        CreateCalendarRequest body = ctx.body(CreateCalendarRequest.class, CreateCalendarRequest.EMPTY);
        ctx.created(CalendarDto.from(schedule(ctx).createCalendar(body.name(), body.color())));
    }

    private void delete(RouteContext ctx) throws Exception {
        schedule(ctx).deleteCalendar(ctx.pathParam("id"));
        ctx.noContent();
    }

    private void changeColor(RouteContext ctx) throws Exception {
        CalendarColorRequest body = ctx.body(CalendarColorRequest.class, CalendarColorRequest.EMPTY);
        ctx.ok(CalendarDto.from(schedule(ctx).updateCalendarColor(ctx.pathParam("id"), body.color())));
    }

    private void toggleVisibility(RouteContext ctx) throws Exception {
        ctx.ok(CalendarDto.from(schedule(ctx).toggleCalendarVisibility(ctx.pathParam("id"))));
    }
}
