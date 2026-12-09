package com.flowplan.config;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import org.testng.annotations.Test;

/** Unit test SEC-01 / SEC-09: production thiếu database hoặc khóa ký thì không được khởi động. */
public class StartupChecksTest {

    private static final String SECRET_32 = "0123456789abcdef0123456789abcdef";

    @Test(description = "SEC-01: production không có DATABASE_URL thì báo lỗi")
    public void productionWithoutDatabaseFails() {
        List<String> problems = StartupChecks.problems(Map.of("APP_ENV", "production", "AUTH_SECRET", SECRET_32));
        assertEquals(problems.size(), 1);
        assertTrue(problems.get(0).contains("DATABASE_URL"), problems.get(0));
    }

    @Test(description = "SEC-09: production thiếu AUTH_SECRET hoặc quá ngắn thì báo lỗi")
    public void productionWithoutStrongSecretFails() {
        assertTrue(StartupChecks.problems(Map.of("APP_ENV", "production", "DATABASE_URL", "postgres://x"))
                .get(0)
                .contains("AUTH_SECRET"));
        assertEquals(
                StartupChecks.problems(
                                Map.of("APP_ENV", "production", "DATABASE_URL", "postgres://x", "AUTH_SECRET", "short"))
                        .size(),
                1);
    }

    @Test(description = "Production đủ cấu hình thì không có lỗi; JDBC_DATABASE_URL cũng được chấp nhận")
    public void productionFullyConfiguredPasses() {
        assertTrue(StartupChecks.problems(
                        Map.of("APP_ENV", "production", "DATABASE_URL", "postgres://x", "AUTH_SECRET", SECRET_32))
                .isEmpty());
        assertTrue(StartupChecks.problems(
                        Map.of("APP_ENV", "PRODUCTION", "JDBC_DATABASE_URL", "jdbc:x", "AUTH_SECRET", SECRET_32))
                .isEmpty());
    }

    @Test(description = "Chạy ở máy (không đặt APP_ENV) thì không bắt buộc gì")
    public void developmentHasNoRequirements() {
        assertTrue(StartupChecks.problems(Map.of()).isEmpty());
    }
}
