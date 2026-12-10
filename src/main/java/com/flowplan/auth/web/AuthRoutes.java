package com.flowplan.auth.web;

import com.flowplan.auth.application.AuthService;
import com.flowplan.auth.domain.UserAccount;
import com.flowplan.schedule.application.UserWorkspaces;
import com.flowplan.shared.error.UnauthorizedException;
import com.flowplan.shared.error.ValidationException;
import com.flowplan.shared.http.RouteContext;
import com.flowplan.shared.http.Router;
import com.flowplan.shared.time.UserTime;
import java.util.Optional;

/** Route {@code /api/v1/auth}: đăng ký, đăng nhập, phiên, hồ sơ (ARCH-05). */
public final class AuthRoutes {

    static final int MAX_PHOTO_CHARS = 1_500_000;
    static final int MAX_CAPTION_CHARS = 120;

    private final AuthService auth;
    private final UserWorkspaces workspaces;
    private final UserTime userTime;
    private final boolean authRequired;
    private final String storage;

    public AuthRoutes(
            AuthService auth, UserWorkspaces workspaces, UserTime userTime, boolean authRequired, String storage) {
        this.auth = auth;
        this.workspaces = workspaces;
        this.userTime = userTime;
        this.authRequired = authRequired;
        this.storage = storage;
    }

    public void register(Router router) {
        router.get("/auth/me", this::me)
                .post("/auth/register", this::registerAccount)
                .post("/auth/login", this::login)
                .post("/auth/logout", this::logout)
                .post("/auth/logout-all", this::logoutEverywhere)
                .put("/auth/profile", this::updateProfile);
    }

    private void me(RouteContext ctx) throws Exception {
        Optional<UserAccount> user = AuthenticationFilter.currentAccount(ctx.request());
        if (user.isPresent()) {
            auth.renewSessionCookie(ctx.request(), ctx.response());
        }
        ctx.ok(session(user.orElse(null)));
    }

    private void registerAccount(RouteContext ctx) throws Exception {
        RegisterRequest body = ctx.body(RegisterRequest.class, RegisterRequest.EMPTY);
        UserAccount created = auth.register(body.fullName(), body.email(), body.password(), body.timeZone());
        String baseDate = isBlank(body.baseDate())
                ? userTime.today(AuthService.zoneOf(created)).toString()
                : body.baseDate();
        workspaces.forUser(created.getId()).seedFreshUserWorkspace(baseDate);
        auth.issueSessionCookie(ctx.request(), ctx.response(), created, rememberMe(body.rememberMe()));
        ctx.created(session(created));
    }

    private void login(RouteContext ctx) throws Exception {
        LoginRequest body = ctx.body(LoginRequest.class, LoginRequest.EMPTY);
        UserAccount user =
                auth.login(body.email(), body.password(), ctx.request().getRemoteAddr());
        workspaces.forUser(user.getId());
        auth.issueSessionCookie(ctx.request(), ctx.response(), user, rememberMe(body.rememberMe()));
        ctx.ok(session(user));
    }

    private void logout(RouteContext ctx) {
        auth.clearSessionCookie(ctx.request(), ctx.response());
        ctx.noContent();
    }

    /** SEC-07: thu hồi mọi phiên của người dùng trên mọi thiết bị, kể cả phiên hiện tại. */
    private void logoutEverywhere(RouteContext ctx) {
        auth.logoutEverywhere(signedIn(ctx).getId());
        auth.clearSessionCookie(ctx.request(), ctx.response());
        ctx.noContent();
    }

    private static UserAccount signedIn(RouteContext ctx) {
        return AuthenticationFilter.currentAccount(ctx.request())
                .orElseThrow(() -> new UnauthorizedException("Vui lòng đăng nhập."));
    }

    private void updateProfile(RouteContext ctx) throws Exception {
        UserAccount current = signedIn(ctx);
        ProfileRequest body = ctx.body(ProfileRequest.class, ProfileRequest.EMPTY);
        UserAccount updated = current.copy();
        if (body.personalPhoto() != null) {
            if (body.personalPhoto().length() > MAX_PHOTO_CHARS) {
                throw new ValidationException("personalPhoto", "Dung lượng ảnh quá lớn.");
            }
            updated.setPersonalPhoto(body.personalPhoto().isBlank() ? null : body.personalPhoto());
        }
        if (body.photoCaption() != null) {
            String caption = body.photoCaption().trim();
            if (caption.length() > MAX_CAPTION_CHARS) {
                caption = caption.substring(0, MAX_CAPTION_CHARS);
            }
            updated.setPhotoCaption(caption.isEmpty() ? null : caption);
        }
        if (body.timeZone() != null) {
            updated.setTimeZone(AuthService.normalizeTimeZone(body.timeZone()));
        }
        ctx.ok(UserDto.from(auth.saveProfile(updated)));
    }

    private SessionDto session(UserAccount user) {
        return new SessionDto(user != null, authRequired, storage, user == null ? null : UserDto.from(user));
    }

    private static boolean rememberMe(Boolean value) {
        return value == null || value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
