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
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class AppContext {

    public static final String DEFAULT_USER_ID = "default";

    private static volatile AppContext instance;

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

    private AppContext(Path storeFile, boolean inMemoryMode) {
        this.validator = new ScheduleValidator();
        this.calendarEngineService = new CalendarEngineService();
        this.smartSchedulerService = new SmartSchedulerService(calendarEngineService);

        if (inMemoryMode) {
            this.dataDir = null;
            this.jdbcStore = null;
            this.storageMode = "memory";
            this.authRequired = false;
            this.userRepository = JsonUserRepository.inMemory();
            this.authService = new AuthService(userRepository, AuthService.resolveOrCreateSecret(null));
            this.defaultRepository = JsonFileScheduleRepository.inMemory();
            this.defaultScheduleService = new ScheduleService(defaultRepository, validator);
            return;
        }

        Path resolvedDir = storeFile != null && storeFile.getParent() != null
                ? storeFile.getParent()
                : Path.of(System.getProperty("user.dir"), "data");
        String envDataDir = System.getenv("FLOWPLAN_DATA_DIR");
        if (envDataDir != null && !envDataDir.isBlank()) {
            resolvedDir = Path.of(envDataDir.trim());
        }
        this.dataDir = resolvedDir;

        String rawAuthFlag = System.getenv("AUTH_REQUIRED");
        this.authRequired = rawAuthFlag == null || !"false".equalsIgnoreCase(rawAuthFlag.trim());

        String dbUrl = firstNonBlank(System.getenv("DATABASE_URL"), System.getenv("JDBC_DATABASE_URL"));
        if (dbUrl != null) {
            this.jdbcStore = new JdbcDataStore(
                    dbUrl,
                    System.getenv("DB_USER"),
                    System.getenv("DB_PASSWORD")
            );
            this.storageMode = jdbcStore.getDialect();
            this.userRepository = jdbcStore.getUserRepository();
            this.defaultRepository = jdbcStore.createUserScheduleRepository(DEFAULT_USER_ID, false);
        } else {
            this.jdbcStore = null;
            this.storageMode = "json";
            this.userRepository = new JsonUserRepository(this.dataDir.resolve("users.json"));
            Path defaultStorePath = storeFile != null ? storeFile : this.dataDir.resolve("flowplan-store.json");
            this.defaultRepository = new JsonFileScheduleRepository(defaultStorePath, false);
        }

        this.authService = new AuthService(userRepository, AuthService.resolveOrCreateSecret(this.dataDir));
        this.defaultScheduleService = new ScheduleService(defaultRepository, validator);
    }

    public static synchronized AppContext initWithStoreFile(Path storeFile) {
        closeQuietly(instance);
        instance = new AppContext(storeFile, false);
        return instance;
    }

    public static synchronized AppContext initInMemory() {
        closeQuietly(instance);
        instance = new AppContext(null, true);
        return instance;
    }

    public static AppContext getInstance() {
        if (instance == null) {
            synchronized (AppContext.class) {
                if (instance == null) {
                    Path defaultStore = Path.of(System.getProperty("user.dir"), "data", "flowplan-store.json");
                    instance = new AppContext(defaultStore, false);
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

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.trim();
        }
        if (b != null && !b.isBlank()) {
            return b.trim();
        }
        return null;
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
