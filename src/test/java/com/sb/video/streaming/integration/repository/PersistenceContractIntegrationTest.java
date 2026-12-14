package com.sb.video.streaming.integration.repository;

import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.repository.VideoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@ActiveProfiles("test")
class PersistenceContractIntegrationTest {

    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired TestEntityManager entityManager;

    @Test
    void refreshTokenRotationFieldsPersistButJtiAndExpiryRemainImmutable() {
        User user = saveUser();
        RefreshToken token = saveToken(user);
        UUID tokenId = token.getId();
        String originalJti = token.getJti();
        Instant originalExpiry = token.getExpiresAt();
        entityManager.clear();

        RefreshToken stored = refreshTokens.findById(tokenId).orElseThrow();
        stored.setRevoked(true);
        stored.setReplacedToken("replacement-jti");
        stored.setJti("changed-jti");
        stored.setExpiresAt(originalExpiry.plusSeconds(3600));
        refreshTokens.saveAndFlush(stored);
        entityManager.clear();

        RefreshToken reloaded = refreshTokens.findById(tokenId).orElseThrow();
        assertTrue(reloaded.isRevoked());
        assertEquals("replacement-jti", reloaded.getReplacedToken());
        assertEquals(originalJti, reloaded.getJti());
        assertEquals(originalExpiry, reloaded.getExpiresAt());
        assertTrue(refreshTokens.findByJti("changed-jti").isEmpty());
    }

    @Test
    void userCannotBeDeletedWhileVideoAndRefreshTokenStillReferenceIt() {
        User user = saveUser();
        videos.saveAndFlush(Video.builder().title("dependent video").user(user).build());
        saveToken(user);
        entityManager.clear();

        users.deleteById(user.getId());
        assertThrows(DataIntegrityViolationException.class, users::flush);
    }

    @Test
    void deletingDependentsFirstAllowsUserDeletionWithoutTouchingAnotherUser() {
        User owner = saveUser();
        User other = saveUser();
        Video ownedVideo = videos.saveAndFlush(Video.builder().title("owned").user(owner).build());
        RefreshToken ownedToken = saveToken(owner);
        Video retainedVideo = videos.saveAndFlush(Video.builder().title("retained").user(other).build());
        RefreshToken retainedToken = saveToken(other);
        entityManager.clear();

        videos.deleteByUserId(owner.getId());
        refreshTokens.deleteAllByUserId(owner.getId());
        users.deleteById(owner.getId());
        users.flush();
        entityManager.clear();

        assertFalse(users.existsById(owner.getId()));
        assertFalse(videos.existsById(ownedVideo.getId()));
        assertFalse(refreshTokens.existsById(ownedToken.getId()));
        assertTrue(users.existsById(other.getId()));
        assertTrue(videos.existsById(retainedVideo.getId()));
        assertTrue(refreshTokens.existsById(retainedToken.getId()));
    }

    private User saveUser() {
        return users.saveAndFlush(User.builder().username(UUID.randomUUID() + "@example.com").build());
    }

    private RefreshToken saveToken(User user) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return refreshTokens.saveAndFlush(RefreshToken.builder()
                .jti(UUID.randomUUID().toString()).user(user)
                .createdAt(now).expiresAt(now.plusSeconds(3600)).build());
    }
}
