package com.sb.video.streaming.unit.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.repository.UserRepository;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldFindUserByUsername() {
        User user = User.builder()
                .username("testuser@example.com")
                .build();
        User savedUser = userRepository.saveAndFlush(user);
        entityManager.clear();

        User result = userRepository.findByUsername("testuser@example.com").orElseThrow();

        assertNotNull(savedUser.getId());
        assertEquals(savedUser.getId(), result.getId());
        assertEquals("testuser@example.com", result.getUsername());
    }

    @Test
    void shouldRejectInvalidEmailOnSave() {
        User user = User.builder().username("not-an-email").build();

        assertThrows(ConstraintViolationException.class, () -> userRepository.saveAndFlush(user));
    }

    @Test
    void shouldReturnEmptyForUnknownUsername() {
        userRepository.saveAndFlush(User.builder().username("known@example.com").build());
        entityManager.clear();

        assertTrue(userRepository.findByUsername("missing@example.com").isEmpty());
    }

    @Test
    void shouldRejectBlankUsername() {
        User user = User.builder().username(" ").build();

        assertThrows(ConstraintViolationException.class, () -> userRepository.saveAndFlush(user));
    }

    @Test
    void shouldRejectDuplicateUsername() {
        userRepository.saveAndFlush(User.builder().username("same@example.com").build());
        entityManager.clear();

        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(User.builder().username("same@example.com").build()));
    }
}
