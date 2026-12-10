package com.flowplan;

import com.flowplan.config.AppConfig;
import com.flowplan.config.AppContext;
import com.flowplan.config.InvalidConfigException;
import com.flowplan.filter.ApiEncodingAndCorsFilter;
import com.flowplan.servlet.AuthServlet;
import com.flowplan.servlet.CalendarServlet;
import com.flowplan.servlet.EventServlet;
import com.flowplan.servlet.HealthServlet;
import com.flowplan.servlet.SmartScheduleServlet;
import com.flowplan.servlet.WorkspaceResolver;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.logging.LogManager;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.servlets.DefaultServlet;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

/**
 * Điểm khởi chạy chính (Embedded Apache Tomcat 10 — Jakarta Servlet 6.0).
 * Mở dự án D:\DuAn\FlowPlan trong IntelliJ IDEA và nhấn Run (▶) trên lớp này
 * để chạy đồng thời Java Servlet API (/api/*) và Giao diện FlowPlan Studio tại http://localhost:8080.
 */
public class FlowPlanServer {

    private Tomcat tomcat;
    private AppContext context;
    private int boundPort;

    static {
        try (InputStream is = FlowPlanServer.class.getResourceAsStream("/logging.properties")) {
            if (is != null) {
                LogManager.getLogManager().readConfiguration(is);
            }
        } catch (IOException ignored) {
        }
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

        // Đăng ký DefaultServlet phục vụ giao diện Web tĩnh trong src/main/webapp
        Tomcat.addServlet(ctx, "default", new DefaultServlet()).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/", "default");

        // Đăng ký các Jakarta Servlet REST API; phụ thuộc truyền qua constructor (ARCH-02)
        WorkspaceResolver workspaces =
                new WorkspaceResolver(context.getAuthService(), context.getWorkspaces(), context.isAuthRequired());
        AuthServlet authServlet = new AuthServlet(
                context.getAuthService(),
                context.getUserRepository(),
                context.getWorkspaces(),
                context.getUserTime(),
                context.isAuthRequired(),
                context.getStorageMode());
        Tomcat.addServlet(ctx, "AuthServlet", authServlet).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/auth/*", "AuthServlet");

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

    private Path resolveWebappDir() {
        Path direct = Path.of("src", "main", "webapp");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path packaged = Path.of("webapp");
        if (Files.isDirectory(packaged)) {
            return packaged;
        }
        Path dockerWebapp = Path.of("/app/webapp");
        if (Files.isDirectory(dockerWebapp)) {
            return dockerWebapp;
        }
        return Path.of(System.getProperty("user.dir"), "src", "main", "webapp");
    }

    public static void main(String[] args) throws Exception {
        AppConfig config;
        try {
            config = AppConfig.fromEnv(System.getenv(), Path.of(System.getProperty("user.dir")));
        } catch (InvalidConfigException ex) {
            System.err.println("FlowPlan không khởi động. " + ex.getMessage());
            System.exit(1);
            return;
        }

        FlowPlanServer server = new FlowPlanServer();
        int runningPort = server.start(config);

        System.out.println("=========================================================");
        System.out.println("  FlowPlan Studio (Java Servlet + Embedded Tomcat 11)");
        System.out.println("  Giao diện Web : http://localhost:" + runningPort);
        System.out.println("  Health Check  : http://localhost:" + runningPort + "/api/health");
        System.out.println("  Kho lưu trữ   : " + server.getContext().getStorageMode());
        System.out.println("  Cấu hình      : " + config);
        System.out.println("=========================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.await();
    }
}
