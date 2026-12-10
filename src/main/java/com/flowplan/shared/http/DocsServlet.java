package com.flowplan.shared.http;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Properties;

/**
 * Trang tài liệu API tại {@code /docs} (ARCH-05): Swagger UI từ webjar, đọc {@code openapi.yaml} trong classpath.
 *
 * <p>Chỉ trả file nằm trong ba nơi cố định: trang {@code docs/} của dự án, spec, và thư mục Swagger UI của webjar;
 * đường dẫn có {@code ..} bị từ chối.
 */
public class DocsServlet extends HttpServlet {

    private static final String WEBJAR_POM = "/META-INF/maven/org.webjars/swagger-ui/pom.properties";
    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=UTF-8",
            "js", "application/javascript; charset=UTF-8",
            "css", "text/css; charset=UTF-8",
            "yaml", "application/yaml; charset=UTF-8",
            "png", "image/png");

    private final String swaggerUiRoot;

    public DocsServlet() {
        this.swaggerUiRoot = "/META-INF/resources/webjars/swagger-ui/" + swaggerUiVersion() + "/";
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo();
        if (path == null) {
            resp.sendRedirect(req.getContextPath() + "/docs/");
            return;
        }
        String resource = resolve(path);
        if (resource == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try (InputStream in = DocsServlet.class.getResourceAsStream(resource)) {
            if (in == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            String ext = resource.substring(resource.lastIndexOf('.') + 1);
            resp.setContentType(TYPES.getOrDefault(ext, "application/octet-stream"));
            resp.setHeader("Cache-Control", "no-cache");
            in.transferTo(resp.getOutputStream());
        }
    }

    private String resolve(String path) {
        if (path.contains("..") || path.contains("\\")) {
            return null;
        }
        if ("/".equals(path)) {
            return "/docs/index.html";
        }
        if ("/init.js".equals(path)) {
            return "/docs/init.js";
        }
        if ("/openapi.yaml".equals(path)) {
            return "/openapi.yaml";
        }
        if (path.startsWith("/swagger-ui/") && path.length() > "/swagger-ui/".length()) {
            return swaggerUiRoot + path.substring("/swagger-ui/".length());
        }
        return null;
    }

    private static String swaggerUiVersion() {
        try (InputStream in = DocsServlet.class.getResourceAsStream(WEBJAR_POM)) {
            if (in == null) {
                throw new IllegalStateException("Thiếu webjar swagger-ui trong classpath.");
            }
            Properties props = new Properties();
            props.load(in);
            return props.getProperty("version");
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
