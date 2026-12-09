package com.flowplan;

import com.flowplan.config.AppContext;
import com.flowplan.config.StartupChecks;
import com.flowplan.filter.ApiEncodingAndCorsFilter;
import com.flowplan.servlet.AuthServlet;
import com.flowplan.servlet.CalendarServlet;
import com.flowplan.servlet.EventServlet;
import com.flowplan.servlet.HealthServlet;
import com.flowplan.servlet.SmartScheduleServlet;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
    private int boundPort;

    static {
        try (InputStream is = FlowPlanServer.class.getResourceAsStream("/logging.properties")) {
            if (is != null) {
                LogManager.getLogManager().readConfiguration(is);
            }
        } catch (IOException ignored) {
        }
    }

    public int start(int port, Path storeFile) throws LifecycleException, IOException {
        if (storeFile != null) {
            AppContext.initWithStoreFile(storeFile);
        } else {
            AppContext.initInMemory();
        }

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

        // Đăng ký các Jakarta Servlet REST API
        Tomcat.addServlet(ctx, "AuthServlet", new AuthServlet()).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/auth/*", "AuthServlet");

        Tomcat.addServlet(ctx, "HealthServlet", new HealthServlet()).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/health", "HealthServlet");

        Tomcat.addServlet(ctx, "EventServlet", new EventServlet()).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/events", "EventServlet");
        ctx.addServletMappingDecoded("/api/events/*", "EventServlet");

        Tomcat.addServlet(ctx, "CalendarServlet", new CalendarServlet()).setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/api/calendars", "CalendarServlet");
        ctx.addServletMappingDecoded("/api/calendars/*", "CalendarServlet");

        Tomcat.addServlet(ctx, "SmartScheduleServlet", new SmartScheduleServlet())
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
        List<String> configProblems = StartupChecks.problems(System.getenv());
        if (!configProblems.isEmpty()) {
            System.err.println("FlowPlan không khởi động vì cấu hình chưa đủ:");
            configProblems.forEach(p -> System.err.println("  - " + p));
            System.exit(1);
        }

        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            port = Integer.parseInt(envPort.trim());
        } else if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        String envDataDir = System.getenv("FLOWPLAN_DATA_DIR");
        Path dataDir = (envDataDir != null && !envDataDir.isBlank())
                ? Path.of(envDataDir.trim())
                : Path.of(System.getProperty("user.dir"), "data");
        Path storeFile = dataDir.resolve("flowplan-store.json");

        FlowPlanServer server = new FlowPlanServer();
        int runningPort = server.start(port, storeFile);

        System.out.println("=========================================================");
        System.out.println("  FlowPlan Studio (Java Servlet + Embedded Tomcat 11)");
        System.out.println("  Giao diện Web : http://localhost:" + runningPort);
        System.out.println("  Health Check  : http://localhost:" + runningPort + "/api/health");
        System.out.println("  Kho lưu trữ   : " + AppContext.getInstance().getStorageMode());
        System.out.println("=========================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.await();
    }
}
