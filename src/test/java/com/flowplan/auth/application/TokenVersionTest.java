package com.flowplan.auth.application;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.flowplan.auth.domain.UserAccount;
import com.flowplan.auth.infrastructure.JsonUserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** SEC-07: thu hồi mọi phiên của một người dùng bằng {@code tokenVersion}. */
public class TokenVersionTest {

    private static final Instant NOW = Instant.parse("2026-12-01T08:00:00Z");
    private static final byte[] SECRET = "test-secret-0123456789abcdef-0123".getBytes(StandardCharsets.UTF_8);

    private AuthService auth;
    private UserAccount user;

    @BeforeMethod
    public void setUp() {
        auth = new AuthService(JsonUserRepository.inMemory(), SECRET, Clock.fixed(NOW, ZoneOffset.UTC));
        user = auth.register("Lê Hoa", "hoa@example.com", "MatKhau123!");
    }

    @Test(description = "SEC-07: đăng xuất mọi nơi làm mọi token đã cấp mất hiệu lực, token mới vẫn dùng được")
    public void logoutEverywhereRevokesIssuedTokens() {
        String laptop = auth.createSignedToken(user, true);
        String phone = auth.createSignedToken(user, false);
        assertTrue(auth.verifyTokenAndLoadUser(phone).isPresent());

        auth.logoutEverywhere(user.getId());

        assertFalse(auth.verifyTokenAndLoadUser(laptop).isPresent(), "token máy tính phải bị thu hồi");
        assertFalse(auth.verifyTokenAndLoadUser(phone).isPresent(), "token điện thoại phải bị thu hồi");
        UserAccount reloaded = auth.login("hoa@example.com", "MatKhau123!", "127.0.0.1");
        assertTrue(auth.verifyTokenAndLoadUser(auth.createSignedToken(reloaded, true))
                .isPresent());
    }

    @Test(description = "SEC-07: gia hạn token đã bị thu hồi cũng không cứu được nó")
    public void renewedRevokedTokenStaysRevoked() {
        String token = auth.createSignedToken(user, true);
        auth.logoutEverywhere(user.getId());

        String renewed = auth.renewToken(token).orElseThrow();

        assertFalse(auth.verifyTokenAndLoadUser(renewed).isPresent());
    }

    @Test(description = "SEC-07: token định dạng trước SEC-07 (4 phần) còn dùng được tới lần thu hồi đầu tiên")
    public void tokenWithoutVersionCountsAsVersionZero() throws Exception {
        long now = NOW.getEpochSecond();
        String payload = Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(user.getId().getBytes(StandardCharsets.UTF_8))
                + "." + (now + 3600) + ".1." + now;
        String legacy = payload + "." + sign(payload);
        assertTrue(auth.verifyTokenAndLoadUser(legacy).isPresent());

        auth.logoutEverywhere(user.getId());

        assertFalse(auth.verifyTokenAndLoadUser(legacy).isPresent());
    }

    private static String sign(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
