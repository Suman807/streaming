package com.sb.video.streaming.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * Seeds a test user into the in-memory H2 database. Active only for the "dev" profile.
 */
@Slf4j
@Configuration
@Profile("dev")
public class DevDataInitializer {

    private static final String TEST_USERNAME = "testuser@example.com";
    private static final String TEST_PASSWORD = "Test@1234";

    private static final String TEST_ADMIN_USERNAME = "testadmin@example.com";

    @Bean
    public CommandLineRunner seedTestUser(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder) {
        return args -> {
            if (userRepository.findByUsername(TEST_USERNAME).isPresent()) {
                return;
            }
            User user = new User();
            user.setUsername(TEST_USERNAME);
            user.setPassword(passwordEncoder.encode(TEST_PASSWORD));
            user.setRole(Role.USER);
            userRepository.save(user);

            User adminUser = User.builder()
                    .username(TEST_ADMIN_USERNAME)
                    .password(passwordEncoder.encode(TEST_PASSWORD))
                    .role(Role.ADMIN)
                    .build();

            userRepository.save(adminUser);
            log.info("Dev test user created: {}", TEST_USERNAME);
        };
    }
}
