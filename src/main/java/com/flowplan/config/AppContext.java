package com.flowplan.config;

import com.flowplan.repository.JdbcDataStore;
import com.flowplan.repository.JsonFileScheduleRepository;
import com.flowplan.repository.JsonUserRepository;
import com.flowplan.repository.ScheduleRepository;
import com.flowplan.repository.UserRepository;
import com.flowplan.service.AuthService;
import com.flowplan.service.CalendarEngineService;
import com.flowplan.service.ScheduleService;
import com.flowplan.service.ScheduleValidator;
import com.flowplan.service.SmartSchedulerService;
import com.flowplan.util.UserTime;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class AppContext {

    public static final String DEFAULT_USER_ID = "default";

    private static volatile AppContext instance;

    private final AppConfig config;
    private final Clock clock;
    private final Path dataDir;
    private final JdbcDataStore jdbcStore;
    private final String storageMode;
    private final boolean authRequired;
    private final ScheduleValidator validator;
    private final CalendarEngineService calendarEngineService;
    private final SmartSchedulerService smartSchedulerService;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final ScheduleRepository defaultRepository;
    private final ScheduleService defaultScheduleService;
    private final ConcurrentMap<String, ScheduleService> userServices = new ConcurrentHashMap<>();

    private AppContext(AppConfig config, boolean inMemoryMode, Clock clock) {
        this.config = config;
        this.clock = clock;
        UserTime.configure(config.zone(), clock);
        this.validator = new ScheduleValidator();
        this.calendarEngineService = new CalendarEngineService();
        this.smartSchedulerService = new SmartSchedulerService(calendarEngineService);

        if (inMemoryMode) {
            this.dataDir = null;
            this.jdbcStore = null;
            this.storageMode = "memory";
            this.authRequired = false;
            this.userRepository = JsonUserRepository.inMemory();
            this.authService = new AuthService(
                    userRepository, AuthService.resolveOrCreateSecret(config.authSecret(), null), clock);
            this.defaultRepository = JsonFileScheduleRepository.inMemory();
            this.defaultScheduleService = new ScheduleService(defaultRepository, validator);
            return;
        }

        this.dataDir = config.dataDir();
        this.authRequired = config.authRequired();

        if (config.databaseUrl() != null) {
            this.jdbcStore = new JdbcDataStore(config.databaseUrl(), config.dbUser(), config.dbPassword());
            this.storageMode = jdbcStore.getDialect();
            this.userRepository = jdbcStore.getUserRepository();
            this.defaultRepository = jdbcStore.createUserScheduleRepository(DEFAULT_USER_ID, false);
        } else {
            this.jdbcStore = null;
            this.storageMode = "json";
            this.userRepository = new JsonUserRepository(dataDir.resolve("users.json"));
            this.defaultRepository = new JsonFileScheduleRepository(dataDir.resolve("flowplan-store.json"), false);
        }

        this.authService =
                new AuthService(userRepository, AuthService.resolveOrCreateSecret(config.authSecret(), dataDir), clock);
        this.defaultScheduleService = new ScheduleService(defaultRepository, validator);
    }

    /** Khởi tạo theo cấu hình đã đọc từ môi trường (gọi từ {@code FlowPlanServer.main}). */
    public static synchronized AppContext init(AppConfig config, Clock clock) {
        closeQuietly(instance);
        instance = new AppContext(config, false, clock);
        return instance;
    }

    /** Khởi tạo lưu trong bộ nhớ, không đọc biến môi trường (dùng cho test). */
    public static synchronized AppContext initInMemory() {
        closeQuietly(instance);
        instance = new AppContext(AppConfig.local(null), true, Clock.systemUTC());
        return instance;
    }

    public static AppContext getInstance() {
        if (instance == null) {
            synchronized (AppContext.class) {
                if (instance == null) {
                    Path dataDir = Path.of(System.getProperty("user.dir"), "data");
                    instance = new AppContext(AppConfig.local(dataDir), false, Clock.systemUTC());
                }
            }
        }
        return instance;
    }

    private static void closeQuietly(AppContext prev) {
        if (prev != null && prev.jdbcStore != null) {
            try {
                prev.jdbcStore.close();
            } catch (Exception ignored) {
            }
        }
    }

    public AppConfig getConfig() {
        return config;
    }

    public Clock getClock() {
        return clock;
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

    public ScheduleRepository getRepository() {
        return defaultRepository;
    }

    public ScheduleValidator getValidator() {
        return validator;
    }

    public CalendarEngineService getCalendarEngineService() {
        return calendarEngineService;
    }

    public SmartSchedulerService getSmartSchedulerService() {
        return smartSchedulerService;
    }

    public ScheduleService getScheduleService() {
        return defaultScheduleService;
    }

    public ScheduleService getScheduleServiceForUser(String userId) {
        if (userId == null || userId.isBlank() || DEFAULT_USER_ID.equals(userId)) {
            return defaultScheduleService;
        }
        String safeUserId = userId.replaceAll("[^a-zA-Z0-9_-]", "");
        return userServices.computeIfAbsent(safeUserId, id -> {
            ScheduleRepository repo;
            if (jdbcStore != null) {
                repo = jdbcStore.createUserScheduleRepository(id, true);
            } else if (dataDir != null) {
                Path userFile = dataDir.resolve("schedules").resolve(id + ".json");
                repo = new JsonFileScheduleRepository(userFile, true);
            } else {
                repo = new JsonFileScheduleRepository(null, true);
            }
            return new ScheduleService(repo, validator);
        });
    }
}
