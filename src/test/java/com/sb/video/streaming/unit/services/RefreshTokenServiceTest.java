package com.sb.video.streaming.unit.services;

import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.services.impl.CookieServiceImpl;
import com.sb.video.streaming.services.RefreshTokenService;
import com.sb.video.streaming.utils.JwtUtils;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test",
        "cloudinary.api_key=test",
        "cloudinary.api_secret=test"
})
class RefreshTokenServiceTest {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private CookieServiceImpl cookieService;

    @Test
    void createAndSaveRefreshTokenPersistsJtiAndUser() {
        User user = saveUser();
        String token = refreshTokenService.createAndSaveRefreshToken(user);
        RefreshToken stored = refreshTokenRepository.findByJti(jwtUtils.getJti(token)).orElseThrow();
        assertEquals(user.getId(), stored.getUser().getId());
        assertFalse(stored.isRevoked());
        assertTrue(stored.getExpiresAt().isAfter(stored.getCreatedAt()));
    }

    @Test
    void cookieReaderIgnoresBodyAndBlankCookie() {
        when(cookieService.getRefreshCookieName()).thenReturn("refreshToken");
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertTrue(refreshTokenService.readRefreshTokenFromRequest(new RefreshTokenRequest("body-token"), request).isEmpty());
        request.setCookies(new Cookie("refreshToken", ""), new Cookie("other", "other-value"));
        assertTrue(refreshTokenService.readRefreshTokenFromRequest(null, request).isEmpty());
        request.setCookies(new Cookie("refreshToken", "cookie-token"));
        assertEquals("cookie-token", refreshTokenService.readRefreshTokenFromRequest(null, request).orElseThrow());
    }

    @Test
    void renewRotatesTokenAndRejectsReplay() {
        User user = saveUser();
        String original = refreshTokenService.createAndSaveRefreshToken(user);
        String originalJti = jwtUtils.getJti(original);
        when(cookieService.getRefreshCookieName()).thenReturn("refreshToken");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refreshToken", original));
        MockHttpServletResponse response = new MockHttpServletResponse();

        TokenResponse result = refreshTokenService.renewRefreshToken(null, request, response);

        assertNotNull(result.accessToken());
        assertEquals(user.getUsername(), result.user().getUsername());
        assertTrue(refreshTokenRepository.findByJti(originalJti).orElseThrow().isRevoked());
        assertTrue(refreshTokenRepository.findByJti(jwtUtils.getJti(result.refreshToken())).isPresent());
        assertThrows(BadCredentialsException.class,
                () -> refreshTokenService.renewRefreshToken(null, request, new MockHttpServletResponse()));
    }

    @Test
    void renewRejectsMissingAndExpiredStoredToken() {
        when(cookieService.getRefreshCookieName()).thenReturn("refreshToken");
        assertThrows(BadCredentialsException.class, () -> refreshTokenService.renewRefreshToken(
                null, new MockHttpServletRequest(), new MockHttpServletResponse()));

        User user = saveUser();
        String token = refreshTokenService.createAndSaveRefreshToken(user);
        RefreshToken stored = refreshTokenRepository.findByJti(jwtUtils.getJti(token)).orElseThrow();
        jdbcTemplate.update("UPDATE refresh_token SET expires_at = ? WHERE id = ?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(1)), stored.getId());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refreshToken", token));
        assertThrows(BadCredentialsException.class,
                () -> refreshTokenService.renewRefreshToken(null, request, new MockHttpServletResponse()));
    }

    @Test
    void getAndSaveHelpersUseRepository() {
        User user = saveUser();
        String token = refreshTokenService.createAndSaveRefreshToken(user);
        RefreshToken stored = refreshTokenService.getByJti(jwtUtils.getJti(token)).orElseThrow();
        assertEquals(stored.getId(), refreshTokenService.getById(stored.getId().toString()).orElseThrow().getId());
        assertTrue(refreshTokenService.getById(UUID.randomUUID().toString()).isEmpty());
        stored.setRevoked(true);
        refreshTokenService.saveRefreshToken(stored);
        assertTrue(refreshTokenRepository.findByJti(stored.getJti()).orElseThrow().isRevoked());
    }

    @Test
    void refreshRotationRollsBackWhenCookieAttachmentFails() {
        User user = saveUser();
        String refreshToken = refreshTokenService.createAndSaveRefreshToken(user);
        String originalJti = jwtUtils.getJti(refreshToken);
        long tokenCountBeforeRefresh = refreshTokenRepository.count();

        when(cookieService.getRefreshCookieName()).thenReturn("refreshToken");
        doAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            throw new IllegalStateException("forced cookie failure");
        }).when(cookieService).attachRefreshCookie(any(HttpServletResponse.class), anyString(), anyInt());

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refreshToken", refreshToken));

        assertThrows(IllegalStateException.class, () -> refreshTokenService.renewRefreshToken(
                null, request, new MockHttpServletResponse()));

        RefreshToken original = refreshTokenRepository.findByJti(originalJti).orElseThrow();
        assertFalse(original.isRevoked());
        assertNull(original.getReplacedToken());
        assertEquals(tokenCountBeforeRefresh, refreshTokenRepository.count());
    }

    private User saveUser() {
        return userRepository.save(User.builder()
                .username("refresh-test-" + UUID.randomUUID() + "@example.com")
                .password("unused").role(Role.USER).build());
    }
}
