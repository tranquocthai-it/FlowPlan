package com.flowplan;

import com.flowplan.assistant.web.SmartScheduleServlet;
import com.flowplan.auth.web.AuthServlet;
import com.flowplan.auth.web.AuthenticationFilter;
import com.flowplan.config.ApiV1;
import com.flowplan.config.AppConfig;
import com.flowplan.config.AppContext;
import com.flowplan.config.InvalidConfigException;
import com.flowplan.schedule.web.CalendarServlet;
import com.flowplan.schedule.web.EventServlet;
import com.flowplan.schedule.web.WorkspaceResolver;
import com.flowplan.shared.http.ApiV1Servlet;
import com.flowplan.shared.http.DocsServlet;
import com.flowplan.shared.http.HealthServlet;
import com.flowplan.shared.http.filter.ApiEncodingAndCorsFilter;
import com.flowplan.shared.http.filter.RequestIdFilter;
import com.flowplan.shared.http.filter.SecurityHeadersFilter;
import com.flowplan.shared.http.filter.StaticCacheFilter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.servlets.DefaultServlet;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.bridge.SLF4JBridgeHandler;

/**
 * Điểm khởi chạy chính (Embedded Apache Tomcat 10 — Jakarta Servlet 6.0).
 * Mở dự án D:\DuAn\FlowPlan trong IntelliJ IDEA và nhấn Run (▶) trên lớp này
 * để chạy đồng thời Java Servlet API (/api/*) và Giao diện FlowPlan Studio tại http://localhost:8080.
 */
public class FlowPlanServer {

    private Tomcat tomcat;
    private AppContext context;
    private int boundPort;

    private static final Logger LOG = LoggerFactory.getLogger(FlowPlanServer.class);

    static {
        // Tomcat ghi log bằng java.util.logging: chuyển hết sang SLF4J / Logback (ARCH-04).
        SLF4JBridgeHandler.removeHandlersForRootLogger();
        SLF4JBridgeHandler.install();
    }

    /** Chạy với dữ liệu trong bộ nhớ (test). {@code port} 0 = cổng ngẫu nhiên. */
    public int start(int port) throws LifecycleException, IOException {
        return start(AppContext.inMemory(Clock.systemUTC()), port);
    }

    /** Chạy theo cấu hình môi trường. */
    public int start(AppConfig config) throws LifecycleException, IOException {
        return start(AppContext.create(config, Clock.systemUTC()), config.port());
    }

    /** Chạy với một context đã dựng sẵn; server sở hữu context và đóng nó khi {@link #stop()}. */
    public int start(AppContext appContext, int port) throws LifecycleException, IOException {
        this.context = appContext;
        return startTomcat(port);
    }

    /** Context đang phục vụ server (test đọc service từ đây). */
    public AppContext getContext() {
        return context;
    }

    private int startTomcat(int port) throws LifecycleException, IOException {
        Path webappDir = resolveWebappDir();
        Path baseDir = Files.createTempDirectory("flowplan-tomcat-");
        baseDir.toFile().deleteOnExit();

        tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.toAbsolutePath().toString());
        tomcat.setPort(port);
        tomcat.getConnector().setProperty("address", "0.0.0.0");

        Context ctx = tomcat.addContext("", webappDir.toAbsolutePath().toString());
        ctx.setParentClassLoader(FlowPlanServer.class.getClassLoader());
        ctx.addWelcomeFile("index.html");

        // MIME types chuẩn cho các tệp tĩnh của Frontend
        ctx.addMimeMapping("html", "text/html; charset=UTF-8");
        ctx.addMimeMapping("js", "application/javascript; charset=UTF-8");
        ctx.addMimeMapping("css", "text/css; charset=UTF-8");
        ctx.addMimeMapping("json", "application/json; charset=UTF-8");
        ctx.addMimeMapping("svg", "image/svg+xml");
        ctx.addMimeMapping("png", "image/png");
        ctx.addMimeMapping("ico", "image/x-icon");
        ctx.addMimeMapping("woff2", "font/woff2");
        ctx.addMimeMapping("woff", "font/woff");

        // Cache cho file tĩnh: file có mã băm cache một năm, còn lại (index.html) luôn hỏi lại server (ARCH-11)
        FilterDef cacheDef = new FilterDef();
        cacheDef.setFilterName("StaticCacheFilter");
        cacheDef.setFilter(new StaticCacheFilter());
        cacheDef.setFilterClass(StaticCacheFilter.class.getName());
        ctx.addFilterDef(cacheDef);

        FilterMap cacheMap = new FilterMap();
        cacheMap.setFilterName("StaticCacheFilter");
        cacheMap.addURLPattern("/*");
        ctx.addFilterMap(cacheMap);

        // Header bảo mật (CSP, nosniff, chặn iframe, HSTS khi HTTPS) cho mọi phản hồi (ARCH-10)
        FilterDef securityDef = new FilterDef();
        securityDef.setFilterName("SecurityHeadersFilter");
        securityDef.setFilter(new SecurityHeadersFilter());
        securityDef.setFilterClass(SecurityHeadersFilter.class.getName());
        ctx.addFilterDef(securityDef);

        FilterMap securityMap = new FilterMap();
        securityMap.setFilterName("SecurityHeadersFilter");
        securityMap.addURLPattern("/*");
        ctx.addFilterMap(securityMap);

        // Mã tra cứu cho mỗi request /api/* (đăng ký trước để mọi filter sau đều có requestId trong log)
        FilterDef requestIdDef = new FilterDef();
        requestIdDef.setFilterName("RequestIdFilter");
        requestIdDef.setFilter(new RequestIdFilter());
        requestIdDef.setFilterClass(RequestIdFilter.class.getName());
        ctx.addFilterDef(requestIdDef);

        FilterMap requestIdMap = new FilterMap();
        requestIdMap.setFilterName("RequestIdFilter");
        requestIdMap.addURLPattern("/api/*");
        ctx.addFilterMap(requestIdMap);

        // Đăng ký Filter UTF-8 & CORS cho /api/*
        FilterDef corsDef = new FilterDef();
        corsDef.setFilterName("ApiEncodingAndCorsFilter");
        corsDef.setFilter(new ApiEncodingAndCorsFilter());
        corsDef.setFilterClass(ApiEncodingAndCorsFilter.class.getName());
        ctx.addFilterDef(corsDef);

        FilterMap corsMap = new FilterMap();
        corsMap.setFilterName("ApiEncodingAndCorsFilter");
        corsMap.addURLPattern("/api/*");
        ctx.addFilterMap(corsMap);

        // Xác thực một lần cho /api/*: đặt người dùng vào request, chặn 401 khi bắt buộc đăng nhập (ARCH-10, SEC-07)
        FilterDef authDef = new FilterDef();
        authDef.setFilterName("AuthenticationFilter");
        authDef.setFilter(new AuthenticationFilter(context.getAuthService(), context.isAuthRequired()));
        authDef.setFilterClass(AuthenticationFilter.class.getName());
        ctx.addFilterDef(authDef);

        FilterMap authMap = new FilterMap();
        authMap.setFilterName("AuthenticationFilter");
        authMap.addURLPattern("/api/*");
        ctx.addFilterMap(authMap);

        // Đăng ký DefaultServlet phục vụ giao diện đã build (target/webapp, ARCH-11)
        Tomcat.addServlet(ctx, "default", new DefaultServlet()).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/", "default");

        // Đăng ký các Jakarta Servlet REST API; phụ thuộc truyền qua constructor (ARCH-02)
        WorkspaceResolver workspaces = new WorkspaceResolver(context.getWorkspaces(), context.isAuthRequired());
        AuthServlet authServlet = new AuthServlet(
                context.getAuthService(),
                context.getWorkspaces(),
                context.getUserTime(),
                context.isAuthRequired(),
                context.getStorageMode());
        Tomcat.addServlet(ctx, "AuthServlet", authServlet).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/auth/*", "AuthServlet");

        // API v1 (ARCH-05): router khai báo, DTO; chạy song song API cũ tới khi frontend chuyển hết.
        Tomcat.addServlet(
                        ctx,
                        "ApiV1Servlet",
                        new ApiV1Servlet(ApiV1.router(new ApiV1.Services(
                                workspaces,
                                context.getAuthService(),
                                context.getWorkspaces(),
                                context.getSmartSchedulerService(),
                                context.getUserTime(),
                                context.isAuthRequired(),
                                context.getStorageMode()))))
                .setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/v1/*", "ApiV1Servlet");

        // Tài liệu API v1 (Swagger UI) tại /docs
        Tomcat.addServlet(ctx, "DocsServlet", new DocsServlet());
        ctx.addServletMappingDecoded("/docs", "DocsServlet");
        ctx.addServletMappingDecoded("/docs/*", "DocsServlet");

        Tomcat.addServlet(ctx, "HealthServlet", new HealthServlet(context.getStorageMode(), context.isAuthRequired()))
                .setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/health", "HealthServlet");

        Tomcat.addServlet(ctx, "EventServlet", new EventServlet(workspaces)).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/events", "EventServlet");
        ctx.addServletMappingDecoded("/api/events/*", "EventServlet");

        Tomcat.addServlet(ctx, "CalendarServlet", new CalendarServlet(workspaces))
                .setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/calendars", "CalendarServlet");
        ctx.addServletMappingDecoded("/api/calendars/*", "CalendarServlet");

        Tomcat.addServlet(
                        ctx,
                        "SmartScheduleServlet",
                        new SmartScheduleServlet(workspaces, context.getSmartSchedulerService(), context.getUserTime()))
                .setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/schedule/*", "SmartScheduleServlet");

        tomcat.start();
        boundPort = tomcat.getConnector().getLocalPort();
        return boundPort;
    }

    public void stop() {
        if (tomcat != null) {
            try {
                tomcat.stop();
                tomcat.destroy();
            } catch (LifecycleException ignored) {
            } finally {
                tomcat = null;
            }
        }
        if (context != null) {
            context.close();
            context = null;
        }
    }

    public int getPort() {
        return boundPort;
    }

    public void await() {
        if (tomcat != null) {
            tomcat.getServer().await();
        }
    }

    /**
     * Thư mục giao diện đã build (ARCH-11): {@code target/webapp} khi chạy từ mã nguồn (Maven gọi Vite ở
     * {@code generate-resources}), {@code webapp} hoặc {@code /app/webapp} khi chạy bản đóng gói / Docker.
     */
    static Path resolveWebappDir() {
        for (Path candidate : List.of(Path.of("target", "webapp"), Path.of("webapp"), Path.of("/app/webapp"))) {
            if (Files.isRegularFile(candidate.resolve("index.html"))) {
                return candidate;
            }
        }
        throw new IllegalStateException("Chưa có giao diện đã build (target/webapp/index.html). Chạy"
                + " `./mvnw generate-resources` (hoặc `npm ci && npm run build`) rồi khởi động lại.");
    }

    public static void main(String[] args) throws Exception {
        AppConfig config;
        try {
            config = AppConfig.fromEnv(System.getenv(), Path.of(System.getProperty("user.dir")));
        } catch (InvalidConfigException ex) {
            // In thẳng ra stderr: cấu hình sai (vd LOG_FORMAT lạ) có thể làm Logback không có nơi ghi log.
            System.err.println("FlowPlan không khởi động. " + ex.getMessage());
            System.exit(1);
            return;
        }

        FlowPlanServer server = new FlowPlanServer();
        int runningPort = server.start(config);

        LOG.info("FlowPlan Studio đã chạy tại http://localhost:{} (health: /api/health)", runningPort);
        LOG.info("Kho lưu trữ: {}. Cấu hình: {}", server.getContext().getStorageMode(), config);

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.await();
    }
}
