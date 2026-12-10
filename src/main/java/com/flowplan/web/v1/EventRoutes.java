package com.flowplan.web.v1;

import com.flowplan.model.CalendarItem;
import com.flowplan.service.ScheduleService;
import com.flowplan.servlet.WorkspaceResolver;
import com.flowplan.web.RouteContext;
import com.flowplan.web.Router;
import java.util.List;

/** Route {@code /api/v1/events}: sự kiện và việc cần làm (ARCH-05). */
public final class EventRoutes {

    private final WorkspaceResolver workspaces;

    public EventRoutes(WorkspaceResolver workspaces) {
        this.workspaces = workspaces;
    }

    public void register(Router router) {
        router.get("/events", this::list)
                .post("/events", this::create)
                .post("/events/reset", this::resetDemo)
                .get("/events/{id}", this::get)
                .put("/events/{id}", this::replace)
                .delete("/events/{id}", this::delete)
                .post("/events/{id}/move", this::move)
                .post("/events/{id}/duplicate", this::duplicate)
                .post("/events/{id}/toggle-complete", this::toggleComplete);
    }

    private ScheduleService schedule(RouteContext ctx) {
        return workspaces.resolve(ctx.request());
    }

    private void list(RouteContext ctx) throws Exception {
        List<EventDto> events = schedule(ctx).listItems(ctx.queryParam("q")).stream()
                .map(EventDto::from)
                .toList();
        ctx.ok(events);
    }

    private void get(RouteContext ctx) throws Exception {
        ctx.ok(EventDto.from(schedule(ctx).getItemOrThrow(ctx.pathParam("id"))));
    }

    private void create(RouteContext ctx) throws Exception {
        EventRequest body = ctx.body(EventRequest.class, EventRequest.EMPTY);
        ctx.created(EventDto.from(schedule(ctx).createItem(body.toNewItem())));
    }

    private void replace(RouteContext ctx) throws Exception {
        ScheduleService svc = schedule(ctx);
        String id = ctx.pathParam("id");
        CalendarItem existing = svc.getItemOrThrow(id);
        EventRequest body = ctx.body(EventRequest.class, EventRequest.EMPTY);
        ctx.ok(EventDto.from(svc.updateItem(id, body.toReplacementOf(existing))));
    }

    private void delete(RouteContext ctx) throws Exception {
        schedule(ctx).deleteItem(ctx.pathParam("id"));
        ctx.noContent();
    }

    private void move(RouteContext ctx) throws Exception {
        MoveEventRequest body = ctx.body(MoveEventRequest.class, MoveEventRequest.EMPTY);
        CalendarItem moved = schedule(ctx)
                .moveOrResizeItem(
                        ctx.pathParam("id"), body.originDate(), body.startDate(), body.startTime(), body.endTime());
        ctx.ok(EventDto.from(moved));
    }

    private void duplicate(RouteContext ctx) throws Exception {
        DuplicateEventRequest body = ctx.body(DuplicateEventRequest.class, DuplicateEventRequest.EMPTY);
        CalendarItem copy =
                schedule(ctx).duplicateItem(ctx.pathParam("id"), body.occurrenceStartDate(), body.occurrenceEndDate());
        ctx.created(EventDto.from(copy));
    }

    private void toggleComplete(RouteContext ctx) throws Exception {
        ToggleCompleteRequest body = ctx.body(ToggleCompleteRequest.class, ToggleCompleteRequest.EMPTY);
        ctx.ok(EventDto.from(schedule(ctx).toggleTaskComplete(ctx.pathParam("id"), body.occurrenceDate())));
    }

    private void resetDemo(RouteContext ctx) throws Exception {
        ResetDemoRequest body = ctx.body(ResetDemoRequest.class, ResetDemoRequest.EMPTY);
        ScheduleService svc = schedule(ctx);
        if (body.baseDate() != null && !body.baseDate().isBlank()) {
            svc.resetDemoData(body.baseDate());
        } else {
            svc.resetDemoData();
        }
        ctx.noContent();
    }
}
