package com.sb.video.streaming.unit.repository;

import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ActiveProfiles("test")
class RefreshTokenRepositoryTest {

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldFindTokenByIdAndJtiAndReturnEmptyForMissingValues() {
        User owner = saveUser("token-owner@example.com");
        RefreshToken saved = saveToken(owner, "known-jti");
        entityManager.clear();

        assertEquals(saved.getId(), refreshTokenRepository.findById(saved.getId()).orElseThrow().getId());
        assertEquals(saved.getId(), refreshTokenRepository.findByJti("known-jti").orElseThrow().getId());
        assertTrue(refreshTokenRepository.findById(UUID.randomUUID()).isEmpty());
        assertTrue(refreshTokenRepository.findByJti("missing-jti").isEmpty());
    }

    @Test
    void shouldDeleteOnlyTokensOwnedByUser() {
        User owner = saveUser("owner@example.com");
        User other = saveUser("other@example.com");
        RefreshToken first = saveToken(owner, "first-jti");
        RefreshToken second = saveToken(owner, "second-jti");
        RefreshToken retained = saveToken(other, "retained-jti");
        entityManager.clear();

        refreshTokenRepository.deleteAllByUserId(owner.getId());
        refreshTokenRepository.flush();
        entityManager.clear();

        assertTrue(refreshTokenRepository.findById(first.getId()).isEmpty());
        assertTrue(refreshTokenRepository.findByJti(second.getJti()).isEmpty());
        assertEquals(retained.getId(), refreshTokenRepository.findByJti(retained.getJti()).orElseThrow().getId());
    }

    @Test
    void shouldAllowDeletingTokensForUserWithNoTokens() {
        User owner = saveUser("owner@example.com");
        User other = saveUser("other@example.com");
        RefreshToken retained = saveToken(other, "retained-jti");
        entityManager.clear();

        refreshTokenRepository.deleteAllByUserId(owner.getId());
        refreshTokenRepository.flush();
        entityManager.clear();

        assertTrue(refreshTokenRepository.findById(retained.getId()).isPresent());
    }

    @Test
    void shouldRejectDuplicateJti() {
        User owner = saveUser("owner@example.com");
        saveToken(owner, "same-jti");
        entityManager.clear();

        assertThrows(DataIntegrityViolationException.class, () -> saveToken(owner, "same-jti"));
    }

    private User saveUser(String username) {
        return userRepository.saveAndFlush(User.builder().username(username).build());
    }

    private RefreshToken saveToken(User owner, String jti) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return refreshTokenRepository.saveAndFlush(RefreshToken.builder()
                .user(owner)
                .jti(jti)
                .createdAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build());
    }
}
