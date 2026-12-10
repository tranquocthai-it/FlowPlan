package com.flowplan.shared.http;

/** Xử lý một route của API; exception được {@code ApiV1Servlet} đổi thành problem+json. */
@FunctionalInterface
public interface RouteHandler {
    void handle(RouteContext ctx) throws Exception;
}
