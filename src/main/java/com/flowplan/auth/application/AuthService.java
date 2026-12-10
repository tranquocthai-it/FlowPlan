package com.flowplan.auth.application;

import com.flowplan.auth.domain.UserAccount;
import com.flowplan.auth.domain.UserRepository;
import com.flowplan.shared.error.TooManyRequestsException;
import com.flowplan.shared.error.UnauthorizedException;
import com.flowplan.shared.error.ValidationException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public class AuthService {

    public static final String SESSION_COOKIE = "FLOWPLAN_SESSION";
    public static final long REMEMBER_ME_SECONDS = 30L * 24 * 3600;
    public static final long SHORT_SESSION_SECONDS = 24L * 3600;
    /** Hạn tối đa của một phiên kể từ lúc đăng nhập, dù được gia hạn bao nhiêu lần (SEC-06). */
    public static final long MAX_SESSION_SECONDS = 30L * 24 * 3600;

    /**
     * Nội dung đã xác thực của token phiên. Thời gian tính bằng giây epoch; {@code tokenVersion} phải trùng số của người
     * dùng thì token mới còn hiệu lực (SEC-07).
     */
    public record SessionClaims(String userId, long expiresAt, boolean rememberMe, long issuedAt, int tokenVersion) {}

    private static final int PBKDF2_ITERATIONS = 65_536;
    private static final int KEY_LENGTH_BITS = 256;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final String[] AVATAR_COLORS = {
        "#0284C7", "#0D9488", "#7C3AED", "#F97316", "#E11D48", "#10B981", "#4F46E5"
    };

    private final UserRepository userRepository;
    private final byte[] hmacSecret;
    private final Clock clock;
    private final LoginThrottle loginThrottle;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository, byte[] hmacSecret) {
        this(userRepository, hmacSecret, Clock.systemUTC());
    }

    public AuthService(UserRepository userRepository, byte[] hmacSecret, Clock clock) {
        this.userRepository = userRepository;
        this.hmacSecret = hmacSecret;
        this.clock = clock;
        this.loginThrottle = new LoginThrottle(clock);
    }

    /**
     * Khóa ký token: lấy {@code configuredSecret} (từ {@code AUTH_SECRET}) nếu có; không thì đọc / sinh
     * {@code dataDir/.auth-secret}; không có thư mục thì sinh ngẫu nhiên cho phiên chạy này. Không còn suy ra khóa từ
     * chuỗi kết nối database (SEC-09).
     */
    public static byte[] resolveOrCreateSecret(String configuredSecret, Path dataDir) {
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            return configuredSecret.trim().getBytes(StandardCharsets.UTF_8);
        }
        if (dataDir != null) {
            Path secretFile = dataDir.resolve(".auth-secret");
            try {
                if (Files.exists(secretFile)) {
                    String saved =
                            Files.readString(secretFile, StandardCharsets.UTF_8).trim();
                    if (saved.length() >= 32) {
                        return saved.getBytes(StandardCharsets.UTF_8);
                    }
                }
                Files.createDirectories(dataDir);
                byte[] generated = new byte[32];
                new SecureRandom().nextBytes(generated);
                String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(generated);
                Files.writeString(secretFile, encoded, StandardCharsets.UTF_8);
                return encoded.getBytes(StandardCharsets.UTF_8);
            } catch (IOException ignored) {
            }
        }
        byte[] fallback = new byte[32];
        new SecureRandom().nextBytes(fallback);
        return fallback;
    }

    public UserAccount register(String fullName, String email, String password) {
        return register(fullName, email, password, null);
    }

    /** Đăng ký kèm múi giờ IANA của trình duyệt (ARCH-08); trống là theo máy chủ, sai thì báo lỗi trường timeZone. */
    public UserAccount register(String fullName, String email, String password, String timeZone) {
        String zone = normalizeTimeZone(timeZone);
        String cleanName = fullName == null ? "" : fullName.trim();
        if (cleanName.length() < 2) {
            throw new ValidationException("fullName", "Vui lòng nhập họ và tên (ít nhất 2 ký tự).");
        }
        if (cleanName.length() > 80) {
            cleanName = cleanName.substring(0, 80);
        }

        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail.isEmpty() || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new ValidationException("email", "Địa chỉ email không đúng định dạng.");
        }

        if (password == null || password.length() < 6) {
            throw new ValidationException("password", "Mật khẩu cần có ít nhất 6 ký tự.");
        }

        synchronized (this) {
            if (userRepository.findByEmail(normalizedEmail).isPresent()) {
                throw new ValidationException("email", "Email này đã được đăng ký tài khoản.");
            }

            String id = "usr-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            int colorIdx = Math.floorMod(normalizedEmail.hashCode(), AVATAR_COLORS.length);
            UserAccount account = new UserAccount(
                    id,
                    normalizedEmail,
                    cleanName,
                    hashPassword(password),
                    AVATAR_COLORS[colorIdx],
                    clock.instant().toString());
            account.setTimeZone(zone);
            return userRepository.save(account);
        }
    }

    /**
     * Chuẩn hóa múi giờ người dùng chọn: trống trả {@code null} (theo máy chủ), tên IANA hợp lệ trả tên chuẩn, sai thì ném
     * {@link ValidationException} trường {@code timeZone}.
     */
    public static String normalizeTimeZone(String timeZone) {
        if (timeZone == null || timeZone.isBlank()) {
            return null;
        }
        try {
            return ZoneId.of(timeZone.trim()).getId();
        } catch (DateTimeException ex) {
            throw new ValidationException("timeZone", "Múi giờ không hợp lệ, ví dụ đúng: Asia/Ho_Chi_Minh.");
        }
    }

    /** Múi giờ đã lưu của người dùng, {@code null} nếu chưa chọn hoặc dữ liệu cũ không đọc được. */
    public static ZoneId zoneOf(UserAccount user) {
        try {
            return user.getTimeZone() == null ? null : ZoneId.of(user.getTimeZone());
        } catch (DateTimeException ex) {
            return null;
        }
    }

    /** Lưu ảnh và chú thích hồ sơ đã được servlet kiểm tra; servlet không chạm repository trực tiếp (ARCH-03). */
    public UserAccount saveProfile(UserAccount updated) {
        return userRepository.save(updated);
    }

    /**
     * Đăng nhập. {@code clientAddress} (địa chỉ IP của request) dùng để khóa tạm sau nhiều lần sai (SEC-03); khi bị
     * khóa ném {@link TooManyRequestsException} kể cả khi mật khẩu đúng.
     */
    public UserAccount login(String email, String password, String clientAddress) {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail.isEmpty() || password == null || password.isEmpty()) {
            throw new ValidationException("email", "Vui lòng nhập đầy đủ email và mật khẩu.");
        }
        loginThrottle.checkAllowed(normalizedEmail, clientAddress);

        Optional<UserAccount> found = userRepository.findByEmail(normalizedEmail);
        if (found.isEmpty() || !verifyPassword(password, found.get().getPasswordHash())) {
            loginThrottle.recordFailure(normalizedEmail, clientAddress);
            throw new UnauthorizedException("Email hoặc mật khẩu không chính xác.");
        }
        loginThrottle.recordSuccess(normalizedEmail, clientAddress);
        return found.get();
    }

    /**
     * Đăng xuất mọi nơi (SEC-07): tăng {@code tokenVersion} của người dùng, mọi token đã cấp mất hiệu lực ngay ở request
     * kế tiếp, trên mọi thiết bị.
     */
    public void logoutEverywhere(String userId) {
        synchronized (this) {
            UserAccount current =
                    userRepository.findById(userId).orElseThrow(() -> new UnauthorizedException("Vui lòng đăng nhập."));
            UserAccount updated = current.copy();
            updated.setTokenVersion(current.getTokenVersion() + 1);
            userRepository.save(updated);
        }
    }

    public Optional<UserAccount> authenticateRequest(HttpServletRequest req) {
        String token = extractToken(req);
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return verifyTokenAndLoadUser(token);
    }

    public void issueSessionCookie(
            HttpServletRequest req, HttpServletResponse resp, UserAccount user, boolean rememberMe) {
        writeSessionCookie(req, resp, createSignedToken(user, rememberMe), rememberMe);
    }

    /**
     * Gia hạn phiên hiện tại (gọi từ {@code /api/auth/me}): giữ lựa chọn "Ghi nhớ" và thời điểm đăng nhập, không vượt
     * {@link #MAX_SESSION_SECONDS}. Không có token hợp lệ thì không làm gì.
     */
    public void renewSessionCookie(HttpServletRequest req, HttpServletResponse resp) {
        String token = extractToken(req);
        if (token == null) {
            return;
        }
        renewToken(token)
                .ifPresent(renewed -> verifyToken(renewed)
                        .ifPresent(claims -> writeSessionCookie(req, resp, renewed, claims.rememberMe())));
    }

    private void writeSessionCookie(
            HttpServletRequest req, HttpServletResponse resp, String token, boolean rememberMe) {
        StringBuilder header = new StringBuilder();
        header.append(SESSION_COOKIE).append('=').append(token).append("; Path=/; HttpOnly; SameSite=Lax");
        if (rememberMe) {
            long remaining = verifyToken(token)
                    .map(c -> c.expiresAt() - clock.instant().getEpochSecond())
                    .orElse(0L);
            header.append("; Max-Age=").append(Math.max(0, remaining));
        }
        if (isHttps(req)) {
            header.append("; Secure");
        }
        resp.addHeader("Set-Cookie", header.toString());
    }

    public void clearSessionCookie(HttpServletRequest req, HttpServletResponse resp) {
        StringBuilder header = new StringBuilder();
        header.append(SESSION_COOKIE).append("=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
        if (isHttps(req)) {
            header.append("; Secure");
        }
        resp.addHeader("Set-Cookie", header.toString());
    }

    /**
     * Token mới cho lần đăng nhập này: {@code base64(userId).hếtHạn.ghiNhớ.lúcĐăngNhập.tokenVersion.chữKý}, mang
     * {@code tokenVersion} hiện tại của người dùng.
     */
    public String createSignedToken(UserAccount user, boolean rememberMe) {
        return createSignedToken(user.getId(), rememberMe, user.getTokenVersion());
    }

    /** Như {@link #createSignedToken(UserAccount, boolean)} với {@code tokenVersion} 0 (dùng trong test gia hạn). */
    public String createSignedToken(String userId, boolean rememberMe) {
        return createSignedToken(userId, rememberMe, 0);
    }

    private String createSignedToken(String userId, boolean rememberMe, int tokenVersion) {
        long now = clock.instant().getEpochSecond();
        return signClaims(new SessionClaims(userId, now + ttlFor(rememberMe), rememberMe, now, tokenVersion));
    }

    /** Token gia hạn từ token hợp lệ; hạn mới không vượt quá lúc đăng nhập + {@link #MAX_SESSION_SECONDS}. */
    public Optional<String> renewToken(String token) {
        return verifyToken(token).map(c -> {
            long now = clock.instant().getEpochSecond();
            long exp = Math.min(now + ttlFor(c.rememberMe()), c.issuedAt() + MAX_SESSION_SECONDS);
            return signClaims(new SessionClaims(c.userId(), exp, c.rememberMe(), c.issuedAt(), c.tokenVersion()));
        });
    }

    public Optional<SessionClaims> verifyToken(String token) {
        if (token == null) {
            return Optional.empty();
        }
        int lastDot = token.lastIndexOf('.');
        if (lastDot <= 0) {
            return Optional.empty();
        }
        String payload = token.substring(0, lastDot);
        String expectedSig = signHmac(payload);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                token.substring(lastDot + 1).getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }

        String[] parts = payload.split("\\.");
        SessionClaims claims;
        try {
            String userId = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            long exp = Long.parseLong(parts[1]);
            if (parts.length == 2) {
                // Token định dạng cũ (trước SEC-06): coi như phiên ghi nhớ, tính hạn tối đa từ bây giờ.
                claims = new SessionClaims(userId, exp, true, clock.instant().getEpochSecond(), 0);
            } else if (parts.length == 4) {
                // Token trước SEC-07 không có tokenVersion: tính là 0, mất hiệu lực từ lần thu hồi đầu tiên.
                claims = new SessionClaims(userId, exp, "1".equals(parts[2]), Long.parseLong(parts[3]), 0);
            } else if (parts.length == 5) {
                claims = new SessionClaims(
                        userId, exp, "1".equals(parts[2]), Long.parseLong(parts[3]), Integer.parseInt(parts[4]));
            } else {
                return Optional.empty();
            }
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }

        if (clock.instant().getEpochSecond() > claims.expiresAt()) {
            return Optional.empty();
        }
        return Optional.of(claims);
    }

    public Optional<UserAccount> verifyTokenAndLoadUser(String token) {
        return verifyToken(token)
                .flatMap(c -> userRepository.findById(c.userId()).filter(u -> u.getTokenVersion() == c.tokenVersion()));
    }

    private String signClaims(SessionClaims c) {
        String payload = Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(c.userId().getBytes(StandardCharsets.UTF_8))
                + "." + c.expiresAt()
                + "." + (c.rememberMe() ? "1" : "0")
                + "." + c.issuedAt()
                + "." + c.tokenVersion();
        return payload + "." + signHmac(payload);
    }

    private static long ttlFor(boolean rememberMe) {
        return rememberMe ? REMEMBER_ME_SECONDS : SHORT_SESSION_SECONDS;
    }

    private String extractToken(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (SESSION_COOKIE.equals(c.getName())
                        && c.getValue() != null
                        && !c.getValue().isBlank()) {
                    return c.getValue().trim();
                }
            }
        }
        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }

    private static boolean isHttps(HttpServletRequest req) {
        if (req.isSecure()) {
            return true;
        }
        String proto = req.getHeader("X-Forwarded-Proto");
        return proto != null && proto.toLowerCase(Locale.ROOT).startsWith("https");
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String hashPassword(String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
        return "pbkdf2$" + PBKDF2_ITERATIONS
                + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(hash);
    }

    private static boolean verifyPassword(String password, String stored) {
        if (stored == null || !stored.startsWith("pbkdf2$")) {
            return false;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(password.toCharArray(), salt, iterations, expected.length * 8);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int bits) {
        try {
            KeySpec spec = new PBEKeySpec(password, salt, iterations, bits);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception ex) {
            throw new IllegalStateException("Lỗi mã hóa mật khẩu: " + ex.getMessage(), ex);
        }
    }

    private String signHmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacSecret, "HmacSHA256"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Lỗi ký phiên đăng nhập: " + ex.getMessage(), ex);
        }
    }
}
