package com.flowplan.shared.http;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Router khai báo {@code method + đường dẫn → handler} (ARCH-05, ADR 0004).
 *
 * <p>Đường dẫn tính từ gốc của API (vd {@code /events/{id}/move}); đoạn {@code {tên}} khớp một đoạn bất kỳ và được
 * truyền cho handler. Route khai báo trước được ưu tiên khi nhiều route cùng khớp.
 */
public final class Router {

    /** Một route đã khai báo. {@code path} giữ nguyên dạng khai báo để đối chiếu với OpenAPI. */
    public record Route(String method, String path, RouteHandler handler) {

        List<String> segments() {
            return split(path);
        }
    }

    /** Kết quả tìm route. */
    public sealed interface Match {}

    public record Found(Route route, Map<String, String> pathParams) implements Match {}

    /** Đường dẫn có nhưng sai phương thức; {@code allowed} dùng cho header {@code Allow}. */
    public record MethodNotAllowed(Set<String> allowed) implements Match {}

    public record NotFound() implements Match {}

    private final List<Route> routes = new ArrayList<>();

    public Router get(String path, RouteHandler handler) {
        return add("GET", path, handler);
    }

    public Router post(String path, RouteHandler handler) {
        return add("POST", path, handler);
    }

    public Router put(String path, RouteHandler handler) {
        return add("PUT", path, handler);
    }

    public Router delete(String path, RouteHandler handler) {
        return add("DELETE", path, handler);
    }

    public Router add(String method, String path, RouteHandler handler) {
        routes.add(new Route(method, path, handler));
        return this;
    }

    public List<Route> routes() {
        return List.copyOf(routes);
    }

    public Match match(String method, String path) {
        List<String> actual = split(path);
        Set<String> allowed = new TreeSet<>();
        for (Route route : routes) {
            Optional<Map<String, String>> params = bind(route.segments(), actual);
            if (params.isEmpty()) {
                continue;
            }
            if (route.method().equalsIgnoreCase(method)) {
                return new Found(route, params.get());
            }
            allowed.add(route.method());
        }
        return allowed.isEmpty() ? new NotFound() : new MethodNotAllowed(allowed);
    }

    private static Optional<Map<String, String>> bind(List<String> pattern, List<String> actual) {
        if (pattern.size() != actual.size()) {
            return Optional.empty();
        }
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < pattern.size(); i++) {
            String p = pattern.get(i);
            String a = actual.get(i);
            if (p.startsWith("{") && p.endsWith("}")) {
                params.put(p.substring(1, p.length() - 1), a);
            } else if (!p.equals(a)) {
                return Optional.empty();
            }
        }
        return Optional.of(params);
    }

    static List<String> split(String path) {
        List<String> out = new ArrayList<>();
        if (path == null) {
            return out;
        }
        for (String part : path.split("/")) {
            if (!part.isEmpty()) {
                out.add(part);
            }
        }
        return out;
    }
}
