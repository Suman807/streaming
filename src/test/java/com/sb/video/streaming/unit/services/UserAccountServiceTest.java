package com.sb.video.streaming.unit.services;

import com.sb.video.streaming.exception.ResourceAlreadyExistsException;
import com.sb.video.streaming.model.CloudinaryAsset;
import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.repository.VideoRepository;
import com.sb.video.streaming.services.impl.VideoServiceImpl;
import com.sb.video.streaming.services.impl.UserServiceImpl;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.CloudinaryService;
import com.sb.video.streaming.services.CloudinaryAsyncService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@DataJpaTest
@ActiveProfiles("test")
@Import({UserServiceImpl.class, VideoServiceImpl.class, UserAccountServiceTest.PasswordConfig.class})
class UserAccountServiceTest {

    @TestConfiguration
    static class PasswordConfig {
        @Bean
        BCryptPasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    @Autowired UserService userService;
    @Autowired UserRepository userRepository;
    @Autowired VideoRepository videoRepository;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired BCryptPasswordEncoder passwordEncoder;

    @MockitoBean CloudinaryService cloudinaryService;
    @MockitoBean CloudinaryAsyncService cloudinaryAsyncService;

    @Test
    void deleteOwnAccountRemovesDependentsAndSchedulesCloudinaryAfterCommit() {
        User user = saveUser("delete");
        User otherUser = saveUser("other");
        Video video = saveVideo(user, "owned", "owned-public-id");
        Video otherVideo = saveVideo(otherUser, "other", "other-public-id");
        RefreshToken token = saveToken(user);

        userService.deleteOwnAccount(user.getId(), "Old@password1");

        assertFalse(videoRepository.existsById(video.getId()));
        assertFalse(refreshTokenRepository.existsById(token.getId()));
        assertTrue(videoRepository.existsById(otherVideo.getId()));
        verifyNoInteractions(cloudinaryAsyncService);

        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertFalse(userRepository.existsById(user.getId()));
        assertFalse(videoRepository.existsById(video.getId()));
        assertFalse(refreshTokenRepository.existsById(token.getId()));
        verify(cloudinaryAsyncService).deleteVideosAsync(List.of("owned-public-id"));
    }

    @Test
    void deleteOwnAccountRejectsIncorrectPasswordWithoutDeletingRows() {
        User user = saveUser("wrong-delete-password");
        Video video = saveVideo(user, "owned", "owned-public-id");

        assertThrows(AccessDeniedException.class,
                () -> userService.deleteOwnAccount(user.getId(), "wrong-password"));

        assertTrue(userRepository.existsById(user.getId()));
        assertTrue(videoRepository.existsById(video.getId()));
        verifyNoInteractions(cloudinaryAsyncService);
    }

    @Test
    void deleteOwnVideoRemovesOnlyOwnedVideoAndSchedulesCloudinaryAfterCommit() {
        User user = saveUser("single-delete");
        Video deleted = saveVideo(user, "deleted", "deleted-public-id");
        Video retained = saveVideo(user, "retained", "retained-public-id");

        userService.deleteOwnVideo(user.getId(), deleted.getId());
        verifyNoInteractions(cloudinaryAsyncService);
        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertFalse(videoRepository.existsById(deleted.getId()));
        assertTrue(videoRepository.existsById(retained.getId()));
        verify(cloudinaryAsyncService).deleteVideosAsync(List.of("deleted-public-id"));
    }

    @Test
    void deleteOwnVideoRejectsAnotherUsersVideo() {
        User owner = saveUser("video-owner");
        User other = saveUser("video-other");
        Video video = saveVideo(owner, "owned", "owned-public-id");

        assertThrows(AccessDeniedException.class,
                () -> userService.deleteOwnVideo(other.getId(), video.getId()));

        assertTrue(videoRepository.existsById(video.getId()));
        verifyNoInteractions(cloudinaryAsyncService);
    }

    @Test
    void deleteOwnVideoReturnsMissingForUnknownVideo() {
        User user = saveUser("missing-video");

        assertThrows(NoSuchElementException.class,
                () -> userService.deleteOwnVideo(user.getId(), UUID.randomUUID()));

        verifyNoInteractions(cloudinaryAsyncService);
    }

    @Test
    void deleteOwnVideoDoesNotCallCloudinaryAfterRollback() {
        User user = saveUser("rollback-video");
        Video video = saveVideo(user, "rollback", "rollback-public-id");

        userService.deleteOwnVideo(user.getId(), video.getId());
        TestTransaction.flagForRollback();
        TestTransaction.end();

        verifyNoInteractions(cloudinaryAsyncService);
    }

    @Test
    void changePasswordHashesNewValueAndRevokesRefreshTokens() {
        User user = saveUser("password");
        RefreshToken token = saveToken(user);

        userService.changePassword(user.getId(), "Old@password1", "New@password1");

        assertTrue(passwordEncoder.matches("New@password1", userRepository.findById(user.getId()).orElseThrow().getPassword()));
        assertFalse(refreshTokenRepository.existsById(token.getId()));
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPassword() {
        User user = saveUser("wrong-password");
        RefreshToken token = saveToken(user);

        assertThrows(AccessDeniedException.class,
                () -> userService.changePassword(user.getId(), "wrong-password", "New@password1"));

        assertTrue(passwordEncoder.matches("Old@password1", userRepository.findById(user.getId()).orElseThrow().getPassword()));
        assertTrue(refreshTokenRepository.existsById(token.getId()));
    }

    @Test
    void updateUsernameSavesEmailAndRevokesRefreshTokens() {
        User user = saveUser("username");
        RefreshToken token = saveToken(user);
        String newUsername = "new-" + UUID.randomUUID() + "@example.com";

        userService.updateUsername(user.getId(), newUsername);

        assertTrue(userRepository.findByUsername(newUsername).isPresent());
        assertFalse(refreshTokenRepository.existsById(token.getId()));
    }

    @Test
    void updateUsernameRejectsDuplicateAndKeepsExistingTokens() {
        User user = saveUser("username-target");
        User existing = saveUser("username-existing");
        RefreshToken token = saveToken(user);

        assertThrows(ResourceAlreadyExistsException.class,
                () -> userService.updateUsername(user.getId(), existing.getUsername()));

        assertTrue(userRepository.findByUsername(user.getUsername()).isPresent());
        assertTrue(refreshTokenRepository.existsById(token.getId()));
    }

    private User saveUser(String prefix) {
        return userRepository.saveAndFlush(User.builder()
                .username(prefix + "-" + UUID.randomUUID() + "@example.com")
                .password(passwordEncoder.encode("Old@password1"))
                .role(Role.USER)
                .build());
    }

    private Video saveVideo(User user, String title, String publicId) {
        return videoRepository.saveAndFlush(Video.builder()
                .title(title)
                .user(user)
                .cloudinary(CloudinaryAsset.builder().publicId(publicId).build())
                .build());
    }

    private RefreshToken saveToken(User user) {
        return refreshTokenRepository.saveAndFlush(RefreshToken.builder()
                .jti(UUID.randomUUID().toString())
                .user(user)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build());
    }
}
