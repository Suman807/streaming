package com.sb.video.streaming.integration.services;

import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.services.CloudinaryAsyncService;
import com.sb.video.streaming.services.CloudinaryService;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.impl.VideoServiceImpl;
import com.sb.video.streaming.services.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@ActiveProfiles("test")
@Import({UserServiceImpl.class, VideoServiceImpl.class, UserServiceStateIntegrationTest.PasswordConfig.class})
class UserServiceStateIntegrationTest {

    @TestConfiguration
    static class PasswordConfig {
        @Bean
        BCryptPasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    @Autowired UserService userService;
    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired BCryptPasswordEncoder passwordEncoder;
    @MockitoBean CloudinaryService cloudinaryService;
    @MockitoBean CloudinaryAsyncService cloudinaryAsyncService;

    @Test
    void registrationPersistsDefaultRoleAndEncodedPassword() {
        String username = "new-" + UUID.randomUUID() + "@example.com";

        userService.registerUser(new RegisterUserDTO(username, "Valid@password1"));
        users.flush();

        User stored = users.findByUsername(username).orElseThrow();
        assertEquals(Role.USER, stored.getRole());
        assertFalse("Valid@password1".equals(stored.getPassword()));
        assertTrue(passwordEncoder.matches("Valid@password1", stored.getPassword()));
    }

    @Test
    void unchangedUsernameKeepsRefreshToken() {
        User user = saveUser();
        RefreshToken token = saveToken(user);

        userService.updateUsername(user.getId(), user.getUsername());
        users.flush();

        assertTrue(users.findByUsername(user.getUsername()).isPresent());
        assertTrue(refreshTokens.existsById(token.getId()));
    }

    @Test
    void passwordChangeRemovesOnlyOwnersRefreshTokens() {
        User owner = saveUser();
        User other = saveUser();
        RefreshToken first = saveToken(owner);
        RefreshToken second = saveToken(owner);
        RefreshToken retained = saveToken(other);

        userService.changePassword(owner.getId(), "Valid@password1", "Changed@password1");

        assertFalse(refreshTokens.existsById(first.getId()));
        assertFalse(refreshTokens.existsById(second.getId()));
        assertTrue(refreshTokens.existsById(retained.getId()));
        assertTrue(passwordEncoder.matches("Changed@password1", users.findById(owner.getId()).orElseThrow().getPassword()));
        assertTrue(passwordEncoder.matches("Valid@password1", users.findById(other.getId()).orElseThrow().getPassword()));
    }

    private User saveUser() {
        return users.saveAndFlush(User.builder()
                .username(UUID.randomUUID() + "@example.com")
                .password(passwordEncoder.encode("Valid@password1"))
                .role(Role.USER).build());
    }

    private RefreshToken saveToken(User user) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return refreshTokens.saveAndFlush(RefreshToken.builder()
                .jti(UUID.randomUUID().toString()).user(user)
                .createdAt(now).expiresAt(now.plusSeconds(3600)).build());
    }
}
