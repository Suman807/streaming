package com.sb.video.streaming.integration.controller;

import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.services.RefreshTokenAsyncService;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RefreshTokenCleanupIntegrationTest extends IntegrationTestSupport {
    @MockitoSpyBean RefreshTokenAsyncService cleanupWorker;

    @Test
    void deletesOnlyTheCurrentUsersExpiredOrRevokedTokens() throws Exception {
        User currentUser = createUser(Role.USER);
        User otherUser = createUser(Role.USER);
        Cookie currentSession = refreshCookie(login(currentUser));
        Cookie secondSession = refreshCookie(login(currentUser));
        Cookie otherSession = refreshCookie(login(otherUser));
        Instant now = Instant.now();
        RefreshToken expired = storeToken(currentUser, now.minusSeconds(60), false);
        RefreshToken revoked = storeToken(currentUser, now.plusSeconds(600), true);
        RefreshToken otherExpired = storeToken(otherUser, now.minusSeconds(60), false);
        RefreshToken otherRevoked = storeToken(otherUser, now.plusSeconds(600), true);

        mvc.perform(delete("/refresh").cookie(currentSession))
                .andExpect(status().isOk())
                .andExpect(content().string("Successfully deleted expired and revoked refresh tokens"));
        verify(cleanupWorker).deleteExpiredAndRevokedTokensAsync(currentUser.getId());

        awaitRemoval(Set.of(expired.getJti(), revoked.getJti()));
        assertEquals(Set.of(jwtUtils.getJti(currentSession.getValue()), jwtUtils.getJti(secondSession.getValue()),
                jwtUtils.getJti(otherSession.getValue()), otherExpired.getJti(), otherRevoked.getJti()), storedJtis());

        mvc.perform(post("/refresh").cookie(currentSession)).andExpect(status().isOk());
        mvc.perform(post("/refresh").cookie(secondSession)).andExpect(status().isOk());
    }

    @Test
    void rejectsMissingMalformedRevokedAndExpiredCookiesWithoutDispatchingCleanup() throws Exception {
        User user = createUser(Role.USER);
        Instant now = Instant.now();
        RefreshToken revoked = storeToken(user, now.plusSeconds(600), true);
        RefreshToken expired = storeToken(user, now.minusSeconds(60), false);

        mvc.perform(delete("/refresh")).andExpect(status().isUnauthorized());
        for (Cookie cookie : List.of(new Cookie("refreshToken", "malformed"),
                signedCookie(revoked, user), signedCookie(expired, user))) {
            mvc.perform(delete("/refresh").cookie(cookie)).andExpect(status().isUnauthorized());
        }

        verifyNoInteractions(cleanupWorker);
        assertEquals(Set.of(revoked.getJti(), expired.getJti()), storedJtis());
    }

    private RefreshToken storeToken(User user, Instant expiresAt, boolean revoked) {
        return refreshTokens.saveAndFlush(RefreshToken.builder()
                .jti(UUID.randomUUID().toString())
                .user(user)
                .createdAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .revoked(revoked)
                .build());
    }

    private Cookie signedCookie(RefreshToken token, User user) {
        var claims = Jwts.claims().add("userId", user.getId()).build();
        String signed = jwtUtils.generateRefreshToken(claims, token.getJti(), user.getUsername());
        return new Cookie("refreshToken", signed);
    }

    private Set<String> storedJtis() {
        return refreshTokens.findAll().stream().map(RefreshToken::getJti).collect(Collectors.toSet());
    }

    private void awaitRemoval(Set<String> expectedDeleted) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        Set<String> remaining = storedJtis();
        while (remaining.stream().anyMatch(expectedDeleted::contains) && System.nanoTime() < deadline) {
            Thread.sleep(25);
            remaining = storedJtis();
        }
        assertFalse(remaining.stream().anyMatch(expectedDeleted::contains), "Cleanup did not remove the expected tokens");
    }
}
