package com.flowplan.persistence;

import static org.testng.Assert.assertTrue;

import com.flowplan.shared.time.UserTime;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;

/**
 * ARCH-09: nền chung cho test chạy trên PostgreSQL thật. Dùng Testcontainers khi có Docker (CI), hoặc máy chủ chỉ
 * định bằng {@code -Dflowplan.test.postgres=jdbc:postgresql://host:port/} (user / mật khẩu qua
 * {@code flowplan.test.postgres.user}, {@code .password}). Mỗi test tạo một database riêng.
 */
public abstract class PostgresIntegrationSupport {

    /** Mọi phiên bản migration hiện có, theo thứ tự. */
    protected static final List<String> ALL_VERSIONS = List.of("1", "2", "3");

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private PostgreSQLContainer container;
    protected String serverUrl;
    protected String user;
    protected String password;
    private final List<JdbcDataStore> stores = new ArrayList<>();

    @BeforeClass
    public void startPostgres() {
        String external = System.getProperty("flowplan.test.postgres");
        if (external != null && !external.isBlank()) {
            serverUrl = external.endsWith("/") ? external : external + "/";
            user = System.getProperty("flowplan.test.postgres.user", "postgres");
            password = System.getProperty("flowplan.test.postgres.password", "");
            return;
        }
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            throw new SkipException(
                    "Không có Docker và không chỉ định flowplan.test.postgres: bỏ qua test PostgreSQL.");
        }
        container = new PostgreSQLContainer("postgres:16-alpine");
        container.start();
        serverUrl = "jdbc:postgresql://" + container.getHost() + ":" + container.getFirstMappedPort() + "/";
        user = container.getUsername();
        password = container.getPassword();
    }

    @AfterClass(alwaysRun = true)
    public void stopPostgres() {
        stores.forEach(JdbcDataStore::close);
        if (container != null) {
            container.stop();
        }
    }

    protected JdbcDataStore open(String db) {
        JdbcDataStore store = new JdbcDataStore(serverUrl + db, user, password, UserTime.systemDefault());
        stores.add(store);
        return store;
    }

    protected String newDatabase() throws SQLException {
        String name = "fp_it_" + ProcessHandle.current().pid() + "_" + COUNTER.incrementAndGet();
        try (Connection conn = DriverManager.getConnection(serverUrl + "postgres", user, password);
                Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE DATABASE " + name);
        }
        return name;
    }

    protected Connection connect(String db) throws SQLException {
        return DriverManager.getConnection(serverUrl + db, user, password);
    }

    protected void execute(String db, String... sql) throws SQLException {
        try (Connection conn = connect(db);
                Statement st = conn.createStatement()) {
            for (String s : sql) {
                st.executeUpdate(s);
            }
        }
    }

    protected long count(String db, String sql) throws SQLException {
        try (Connection conn = connect(db);
                Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    protected List<String> appliedVersions(String db) throws SQLException {
        List<String> versions = new ArrayList<>();
        try (Connection conn = connect(db);
                Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery(
                        "SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank")) {
            while (rs.next()) {
                versions.add(rs.getString(1));
            }
        }
        assertTrue(!versions.isEmpty(), "chưa có lịch sử Flyway");
        return versions;
    }
}
