package com.flowplan.config;

import com.flowplan.assistant.application.SmartSchedulerService;
import com.flowplan.auth.application.AuthService;
import com.flowplan.auth.domain.UserRepository;
import com.flowplan.auth.infrastructure.JsonUserRepository;
import com.flowplan.persistence.JdbcDataStore;
import com.flowplan.schedule.application.CalendarEngineService;
import com.flowplan.schedule.application.ScheduleService;
import com.flowplan.schedule.application.ScheduleValidator;
import com.flowplan.schedule.application.UserWorkspaces;
import com.flowplan.schedule.domain.ScheduleRepository;
import com.flowplan.schedule.infrastructure.JsonFileScheduleRepository;
import com.flowplan.shared.time.UserTime;
import java.nio.file.Path;
import java.time.Clock;
import java.util.function.Function;

/**
 * Composition root (ARCH-02): dựng toàn bộ đồ thị đối tượng một lần từ {@link AppConfig} và {@link Clock}.
 *
 * <p>Không lớp nào trong {@code src/main} tự tìm phụ thuộc; {@code FlowPlanServer} lấy các service từ đây rồi truyền
 * vào servlet qua constructor. Mỗi lần gọi {@link #create} hoặc {@link #inMemory} cho một context độc lập.
 */
public final class AppContext implements AutoCloseable {

    /** Chỉ để bộ test môn học cũ đọc context của server vừa chạy. Mã chính không được dùng. */
    private static volatile AppContext lastCreated;

    private final AppConfig config;
    private final UserTime userTime;
    private final JdbcDataStore jdbcStore;
    private final String storageMode;
    private final boolean authRequired;
    private final SmartSchedulerService smartSchedulerService;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final UserWorkspaces workspaces;

    private AppContext(AppConfig config, boolean inMemoryMode, Clock clock) {
        this.config = config;
        this.userTime = new UserTime(config.zone(), clock);
        ScheduleValidator validator = new ScheduleValidator();
        this.smartSchedulerService = new SmartSchedulerService(new CalendarEngineService());

        Path dataDir = inMemoryMode ? null : config.dataDir();
        ScheduleRepository defaultRepository;
        Function<String, ScheduleRepository> userRepositoryFactory;

        if (inMemoryMode) {
            this.jdbcStore = null;
            this.storageMode = "memory";
            this.authRequired = false;
            this.userRepository = JsonUserRepository.inMemory();
            defaultRepository = JsonFileScheduleRepository.inMemory(userTime);
            userRepositoryFactory = id -> new JsonFileScheduleRepository(null, true, userTime);
        } else if (config.databaseUrl() != null) {
            this.jdbcStore = new JdbcDataStore(config.databaseUrl(), config.dbUser(), config.dbPassword(), userTime);
            this.storageMode = jdbcStore.getDialect();
            this.authRequired = config.authRequired();
            this.userRepository = jdbcStore.getUserRepository();
            defaultRepository = jdbcStore.createUserScheduleRepository(UserWorkspaces.DEFAULT_USER_ID, false);
            userRepositoryFactory = id -> jdbcStore.createUserScheduleRepository(id, true);
        } else {
            this.jdbcStore = null;
            this.storageMode = "json";
            this.authRequired = config.authRequired();
            this.userRepository = new JsonUserRepository(dataDir.resolve("users.json"));
            defaultRepository = new JsonFileScheduleRepository(dataDir.resolve("flowplan-store.json"), false, userTime);
            userRepositoryFactory = id ->
                    new JsonFileScheduleRepository(dataDir.resolve("schedules").resolve(id + ".json"), true, userTime);
        }

        this.authService =
                new AuthService(userRepository, AuthService.resolveOrCreateSecret(config.authSecret(), dataDir), clock);
        this.workspaces =
                new UserWorkspaces(new ScheduleService(defaultRepository, validator), userRepositoryFactory, validator);
        lastCreated = this;
    }

    /** Dựng context theo cấu hình đã đọc từ môi trường. */
    public static AppContext create(AppConfig config, Clock clock) {
        return new AppContext(config, false, clock);
    }

    /** Dựng context lưu trong bộ nhớ, không đọc biến môi trường và không ghi file (dùng cho test). */
    public static AppContext inMemory(Clock clock) {
        return new AppContext(AppConfig.local(null), true, clock);
    }

    /**
     * Context được dựng gần nhất.
     *
     * @deprecated chỉ giữ cho {@code StudioTest} (bộ test môn học không được sửa). Mã chính nhận phụ thuộc qua
     *     constructor; test mới dùng {@code FlowPlanServer#getContext()}.
     */
    @Deprecated
    public static AppContext getInstance() {
        AppContext ctx = lastCreated;
        if (ctx == null) {
            throw new IllegalStateException("Chưa có AppContext nào được dựng.");
        }
        return ctx;
    }

    @Override
    public void close() {
        if (jdbcStore != null) {
            try {
                jdbcStore.close();
            } catch (Exception ignored) {
            }
        }
    }

    public AppConfig getConfig() {
        return config;
    }

    public UserTime getUserTime() {
        return userTime;
    }

    public boolean isAuthRequired() {
        return authRequired;
    }

    public String getStorageMode() {
        return storageMode;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    public SmartSchedulerService getSmartSchedulerService() {
        return smartSchedulerService;
    }

    public UserWorkspaces getWorkspaces() {
        return workspaces;
    }

    /** Không gian lịch mặc định (khi không bắt đăng nhập). */
    public ScheduleService getScheduleService() {
        return workspaces.defaultWorkspace();
    }
}
