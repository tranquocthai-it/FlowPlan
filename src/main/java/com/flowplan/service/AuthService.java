package com.flowplan.service;

import com.flowplan.model.UserAccount;
import com.flowplan.repository.UserRepository;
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
import java.time.Instant;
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
    public static final long REMEMBER_ME_SECONDS = 90L * 24 * 3600;
    public static final long SHORT_SESSION_SECONDS = 24L * 3600;

    private static final int PBKDF2_ITERATIONS = 65_536;
    private static final int KEY_LENGTH_BITS = 256;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final String[] AVATAR_COLORS = {
        "#0284C7", "#0D9488", "#7C3AED", "#F97316", "#E11D48", "#10B981", "#4F46E5"
    };

    private final UserRepository userRepository;
    private final byte[] hmacSecret;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository, byte[] hmacSecret) {
        this.userRepository = userRepository;
        this.hmacSecret = hmacSecret;
    }

    public static byte[] resolveOrCreateSecret(Path dataDir) {
        String envSecret = System.getenv("AUTH_SECRET");
        if (envSecret != null && envSecret.trim().length() >= 16) {
            return envSecret.trim().getBytes(StandardCharsets.UTF_8);
        }
        String dbUrl = System.getenv("DATABASE_URL");
        if (dbUrl != null && !dbUrl.isBlank()) {
            return ("flowplan-hmac-" + dbUrl.trim()).getBytes(StandardCharsets.UTF_8);
        }
        if (dataDir != null) {
            Path secretFile = dataDir.resolve(".auth-secret");
            try {
                if (Files.exists(secretFile)) {
                    String saved = Files.readString(secretFile, StandardCharsets.UTF_8).trim();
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
                    Instant.now().toString()
            );
            return userRepository.save(account);
        }
    }

    public UserAccount login(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail.isEmpty() || password == null || password.isEmpty()) {
            throw new ValidationException("email", "Vui lòng nhập đầy đủ email và mật khẩu.");
        }

        Optional<UserAccount> found = userRepository.findByEmail(normalizedEmail);
        if (found.isEmpty() || !verifyPassword(password, found.get().getPasswordHash())) {
            throw new UnauthorizedException("Email hoặc mật khẩu không chính xác.");
        }
        return found.get();
    }

    public Optional<UserAccount> authenticateRequest(HttpServletRequest req) {
        String token = extractToken(req);
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return verifyTokenAndLoadUser(token);
    }

    public void issueSessionCookie(
            HttpServletRequest req,
            HttpServletResponse resp,
            UserAccount user,
            boolean rememberMe
    ) {
        long ttl = rememberMe ? REMEMBER_ME_SECONDS : SHORT_SESSION_SECONDS;
        String token = createSignedToken(user.getId(), ttl);
        boolean secure = isHttps(req);

        StringBuilder header = new StringBuilder();
        header.append(SESSION_COOKIE).append('=').append(token)
                .append("; Path=/; HttpOnly; SameSite=Lax");
        if (rememberMe) {
            header.append("; Max-Age=").append(REMEMBER_ME_SECONDS);
        }
        if (secure) {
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

    public String createSignedToken(String userId, long ttlSeconds) {
        long exp = Instant.now().getEpochSecond() + ttlSeconds;
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(userId.getBytes(StandardCharsets.UTF_8)) + "." + exp;
        String sig = signHmac(payload);
        return payload + "." + sig;
    }

    public Optional<UserAccount> verifyTokenAndLoadUser(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        String payload = parts[0] + "." + parts[1];
        String expectedSig = signHmac(payload);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8)
        )) {
            return Optional.empty();
        }

        long exp;
        String userId;
        try {
            exp = Long.parseLong(parts[1]);
            userId = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }

        if (Instant.now().getEpochSecond() > exp) {
            return Optional.empty();
        }
        return userRepository.findById(userId);
    }

    private String extractToken(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (SESSION_COOKIE.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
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
