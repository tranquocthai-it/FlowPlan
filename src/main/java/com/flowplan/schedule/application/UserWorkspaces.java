package com.flowplan.schedule.application;

import com.flowplan.schedule.domain.ScheduleRepository;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * Mỗi người dùng một {@link ScheduleService} riêng; không đăng nhập thì dùng không gian mặc định.
 *
 * <p>Cách tạo kho dữ liệu cho người dùng mới (file JSON, JDBC hay bộ nhớ) do composition root quyết định qua
 * {@code repositoryFactory}.
 */
public final class UserWorkspaces {

    public static final String DEFAULT_USER_ID = "default";

    private final ScheduleService defaultService;
    private final Function<String, ScheduleRepository> repositoryFactory;
    private final ScheduleValidator validator;
    private final ConcurrentMap<String, ScheduleService> services = new ConcurrentHashMap<>();

    public UserWorkspaces(
            ScheduleService defaultService,
            Function<String, ScheduleRepository> repositoryFactory,
            ScheduleValidator validator) {
        this.defaultService = Objects.requireNonNull(defaultService);
        this.repositoryFactory = Objects.requireNonNull(repositoryFactory);
        this.validator = Objects.requireNonNull(validator);
    }

    public ScheduleService defaultWorkspace() {
        return defaultService;
    }

    public ScheduleService forUser(String userId) {
        if (userId == null || userId.isBlank() || DEFAULT_USER_ID.equals(userId)) {
            return defaultService;
        }
        String safeUserId = userId.replaceAll("[^a-zA-Z0-9_-]", "");
        return services.computeIfAbsent(safeUserId, id -> new ScheduleService(repositoryFactory.apply(id), validator));
    }
}
