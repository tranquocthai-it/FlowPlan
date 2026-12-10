package com.flowplan.auth.web;

import com.flowplan.auth.application.AuthService;
import com.flowplan.auth.domain.UserAccount;
import com.flowplan.schedule.application.UserWorkspaces;
import com.flowplan.shared.http.BaseJsonServlet;
import com.flowplan.shared.time.UserTime;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class AuthServlet extends BaseJsonServlet {

    private final AuthService auth;
    private final UserWorkspaces workspaces;
    private final UserTime userTime;
    private final boolean authRequired;
    private final String storageMode;

    public AuthServlet(
            AuthService auth, UserWorkspaces workspaces, UserTime userTime, boolean authRequired, String storageMode) {
        this.auth = auth;
        this.workspaces = workspaces;
        this.userTime = userTime;
        this.authRequired = authRequired;
        this.storageMode = storageMode;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            String[] segments = pathSegments(req);
            if (segments.length == 1 && "me".equals(segments[0])) {
                Optional<UserAccount> user = AuthenticationFilter.currentAccount(req);

                Map<String, Object> body = new LinkedHashMap<>();
                body.put("authRequired", authRequired);
                body.put("storage", storageMode);
                if (user.isPresent()) {
                    auth.renewSessionCookie(req, resp);
                    body.put("authenticated", true);
                    body.put("user", user.get().toPublicView());
                } else {
                    body.put("authenticated", false);
                    body.put("user", null);
                }
                writeJson(resp, HttpServletResponse.SC_OK, body);
                return;
            }
            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
                return;
            }

            String action = segments[0];

            if ("register".equals(action)) {
                @SuppressWarnings("unchecked")
                Map<String, Object> payload = readBody(req, Map.class);
                String fullName = str(payload.get("fullName"));
                String email = str(payload.get("email"));
                String password = str(payload.get("password"));
                boolean rememberMe = boolOrTrue(payload.get("rememberMe"));
                String baseDate = str(payload.get("baseDate"));
                UserAccount created = auth.register(fullName, email, password, str(payload.get("timeZone")));
                if (baseDate.isEmpty()) {
                    baseDate = userTime.today(AuthService.zoneOf(created)).toString();
                }

                workspaces.forUser(created.getId()).seedFreshUserWorkspace(baseDate);
                auth.issueSessionCookie(req, resp, created, rememberMe);

                Map<String, Object> out = new LinkedHashMap<>();
                out.put("authenticated", true);
                out.put("authRequired", authRequired);
                out.put("user", created.toPublicView());
                writeJson(resp, HttpServletResponse.SC_CREATED, out);
                return;
            }

            if ("login".equals(action)) {
                @SuppressWarnings("unchecked")
                Map<String, Object> payload = readBody(req, Map.class);
                String email = str(payload.get("email"));
                String password = str(payload.get("password"));
                boolean rememberMe = boolOrTrue(payload.get("rememberMe"));

                UserAccount user = auth.login(email, password, req.getRemoteAddr());
                workspaces.forUser(user.getId());
                auth.issueSessionCookie(req, resp, user, rememberMe);

                Map<String, Object> out = new LinkedHashMap<>();
                out.put("authenticated", true);
                out.put("authRequired", authRequired);
                out.put("user", user.toPublicView());
                writeJson(resp, HttpServletResponse.SC_OK, out);
                return;
            }

            if ("logout".equals(action)) {
                auth.clearSessionCookie(req, resp);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("authenticated", false);
                out.put("authRequired", authRequired);
                writeJson(resp, HttpServletResponse.SC_OK, out);
                return;
            }

            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
        });
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(req, resp, () -> {
            String[] segments = pathSegments(req);
            if (segments.length == 1 && "profile".equals(segments[0])) {
                Optional<UserAccount> current = AuthenticationFilter.currentAccount(req);
                if (current.isEmpty()) {
                    writeError(req, resp, HttpServletResponse.SC_UNAUTHORIZED, null, "Vui lòng đăng nhập.");
                    return;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> payload = readBody(req, Map.class);
                UserAccount updated = current.get().copy();
                if (payload.containsKey("personalPhoto")) {
                    String photo =
                            payload.get("personalPhoto") == null ? null : String.valueOf(payload.get("personalPhoto"));
                    if (photo != null && photo.length() > 1_500_000) {
                        writeError(
                                req,
                                resp,
                                HttpServletResponse.SC_BAD_REQUEST,
                                "personalPhoto",
                                "Dung lượng ảnh quá lớn.");
                        return;
                    }
                    updated.setPersonalPhoto(photo != null && photo.isBlank() ? null : photo);
                }
                if (payload.containsKey("photoCaption")) {
                    String caption = payload.get("photoCaption") == null
                            ? ""
                            : String.valueOf(payload.get("photoCaption")).trim();
                    if (caption.length() > 120) {
                        caption = caption.substring(0, 120);
                    }
                    updated.setPhotoCaption(caption.isEmpty() ? null : caption);
                }
                UserAccount saved = auth.saveProfile(updated);
                writeJson(resp, HttpServletResponse.SC_OK, Map.of("user", saved.toPublicView()));
                return;
            }
            writeError(req, resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
        });
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static boolean boolOrTrue(Object v) {
        if (v == null) {
            return true;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        return !"false".equalsIgnoreCase(String.valueOf(v).trim());
    }
}
