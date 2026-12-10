package com.flowplan.shared.http;

import com.flowplan.shared.json.JsonMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Request, response và tham số đường dẫn của một lần gọi route, kèm các hàm đọc / ghi JSON. */
public final class RouteContext {

    private final HttpServletRequest request;
    private final HttpServletResponse response;
    private final Map<String, String> pathParams;

    public RouteContext(HttpServletRequest request, HttpServletResponse response, Map<String, String> pathParams) {
        this.request = request;
        this.response = response;
        this.pathParams = Map.copyOf(pathParams);
    }

    public HttpServletRequest request() {
        return request;
    }

    public HttpServletResponse response() {
        return response;
    }

    public String pathParam(String name) {
        return pathParams.get(name);
    }

    public String queryParam(String name) {
        return request.getParameter(name);
    }

    /** Đọc body JSON thành {@code type}; body rỗng trả về {@code emptyValue}. */
    public <T> T body(Class<T> type, T emptyValue) throws IOException {
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        try (InputStream in = request.getInputStream()) {
            byte[] bytes = in.readAllBytes();
            if (bytes.length == 0 || new String(bytes, StandardCharsets.UTF_8).isBlank()) {
                return emptyValue;
            }
            T value = JsonMapper.get().readValue(bytes, type);
            return value != null ? value : emptyValue;
        }
    }

    public void json(int status, Object payload) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json; charset=UTF-8");
        JsonMapper.get().writeValue(response.getOutputStream(), payload);
    }

    public void ok(Object payload) throws IOException {
        json(HttpServletResponse.SC_OK, payload);
    }

    public void created(Object payload) throws IOException {
        json(HttpServletResponse.SC_CREATED, payload);
    }

    public void noContent() {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }
}
