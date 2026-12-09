package com.flowplan.servlet;

import com.flowplan.config.AppContext;
import com.flowplan.model.UserAccount;
import com.flowplan.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class AuthServlet extends BaseJsonServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(resp, () -> {
            String[] segments = pathSegments(req);
            if (segments.length == 1 && "me".equals(segments[0])) {
                AppContext ctx = AppContext.getInstance();
                AuthService auth = ctx.getAuthService();
                Optional<UserAccount> user = auth.authenticateRequest(req);

                Map<String, Object> body = new LinkedHashMap<>();
                body.put("authRequired", ctx.isAuthRequired());
                body.put("storage", ctx.getStorageMode());
                if (user.isPresent()) {
                    auth.issueSessionCookie(req, resp, user.get(), true);
                    body.put("authenticated", true);
                    body.put("user", user.get().toPublicView());
                } else {
                    body.put("authenticated", false);
                    body.put("user", null);
                }
                writeJson(resp, HttpServletResponse.SC_OK, body);
                return;
            }
            writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(resp, () -> {
            String[] segments = pathSegments(req);
            if (segments.length != 1) {
                writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
                return;
            }

            AppContext ctx = AppContext.getInstance();
            AuthService auth = ctx.getAuthService();
            String action = segments[0];

            if ("register".equals(action)) {
                @SuppressWarnings("unchecked")
                Map<String, Object> payload = readBody(req, Map.class);
                String fullName = str(payload.get("fullName"));
                String email = str(payload.get("email"));
                String password = str(payload.get("password"));
                boolean rememberMe = boolOrTrue(payload.get("rememberMe"));
                String baseDate = str(payload.get("baseDate"));
                if (baseDate.isEmpty()) {
                    baseDate = LocalDate.now().toString();
                }

                UserAccount created = auth.register(fullName, email, password);
                ctx.getScheduleServiceForUser(created.getId()).seedFreshUserWorkspace(baseDate);
                auth.issueSessionCookie(req, resp, created, rememberMe);

                Map<String, Object> out = new LinkedHashMap<>();
                out.put("authenticated", true);
                out.put("authRequired", ctx.isAuthRequired());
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

                UserAccount user = auth.login(email, password);
                ctx.getScheduleServiceForUser(user.getId());
                auth.issueSessionCookie(req, resp, user, rememberMe);

                Map<String, Object> out = new LinkedHashMap<>();
                out.put("authenticated", true);
                out.put("authRequired", ctx.isAuthRequired());
                out.put("user", user.toPublicView());
                writeJson(resp, HttpServletResponse.SC_OK, out);
                return;
            }

            if ("logout".equals(action)) {
                auth.clearSessionCookie(req, resp);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("authenticated", false);
                out.put("authRequired", ctx.isAuthRequired());
                writeJson(resp, HttpServletResponse.SC_OK, out);
                return;
            }

            writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
        });
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handleSafely(resp, () -> {
            String[] segments = pathSegments(req);
            if (segments.length == 1 && "profile".equals(segments[0])) {
                AppContext ctx = AppContext.getInstance();
                Optional<UserAccount> current = ctx.getAuthService().authenticateRequest(req);
                if (current.isEmpty()) {
                    writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, null, "Vui lòng đăng nhập.");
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
                                resp, HttpServletResponse.SC_BAD_REQUEST, "personalPhoto", "Dung lượng ảnh quá lớn.");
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
                UserAccount saved = ctx.getUserRepository().save(updated);
                writeJson(resp, HttpServletResponse.SC_OK, Map.of("user", saved.toPublicView()));
                return;
            }
            writeError(resp, HttpServletResponse.SC_NOT_FOUND, null, "Đường dẫn xác thực không tồn tại.");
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
