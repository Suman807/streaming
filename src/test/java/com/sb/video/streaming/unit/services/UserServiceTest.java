package com.sb.video.streaming.unit.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.exception.ResourceAlreadyExistsException;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.services.impl.UserServiceImpl;
import com.sb.video.streaming.services.VideoService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private BCryptPasswordEncoder passwordEncoder;

    @Mock
    private VideoService videoService;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @BeforeEach
    void setUp(){
        MockitoAnnotations.openMocks(this);
    }


    @Test
    void getUserByName_ShouldReturnUser_WhenUserExists(){
        String username = "Sani";
        User mockUser = User.builder().username(username).build();

        when(userRepository.findByUsername(username)).thenReturn(Optional.of(mockUser));

        //act
        User result = userService.getUserByName(username);

        //assert
        assertNotNull(result);
        assertEquals(username, result.getUsername());
        verify(userRepository, times(1)).findByUsername(username);
    }

    @Test
    void getUserByName_ShouldThrow_WhenUserDoesNotExist(){
        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> userService.getUserByName("unknown"));
        assertEquals("user not found", exception.getMessage());
        verify(userRepository).findByUsername("unknown");
    }

    @Test
    void getUserByIdReturnsExistingUserOrThrowsForMissingId() {
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).build();
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        assertEquals(user, userService.getUserById(id));

        UUID missing = UUID.randomUUID();
        when(userRepository.findById(missing)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> userService.getUserById(missing));
    }

    @Test
    void getAllUsersReturnsRepositoryResultsIncludingEmptyList() {
        User user = User.builder().username("a@example.com").build();
        when(userRepository.findAll()).thenReturn(List.of(user), List.of());
        assertEquals(List.of(user), userService.getAllUsers());
        assertEquals(List.of(), userService.getAllUsers());
    }

    @Test
    void registerHashesPasswordAndSavesNewUser() {
        RegisterUserDTO request = new RegisterUserDTO("new@example.com", "Valid@1234");
        when(userRepository.findByUsername(request.getUsername())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(request.getPassword())).thenReturn("hashed");

        userService.registerUser(request);

        org.mockito.ArgumentCaptor<User> saved = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("new@example.com", saved.getValue().getUsername());
        assertEquals("hashed", saved.getValue().getPassword());
    }

    @Test
    void registerRejectsDuplicateUsername() {
        RegisterUserDTO request = new RegisterUserDTO("taken@example.com", "Valid@1234");
        when(userRepository.findByUsername(request.getUsername())).thenReturn(Optional.of(User.builder().build()));
        assertThrows(ResourceAlreadyExistsException.class, () -> userService.registerUser(request));
        org.mockito.Mockito.verify(userRepository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    void isUserExistReflectsLookupResult() {
        when(userRepository.findByUsername("present@example.com")).thenReturn(Optional.of(User.builder().build()));
        when(userRepository.findByUsername("missing@example.com")).thenReturn(Optional.empty());
        assertTrue(userService.isUserExist("present@example.com"));
        assertFalse(userService.isUserExist("missing@example.com"));
    }

    @Test
    void deleteUserRemovesVideosAndTokensBeforeUser() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.of(User.builder().id(id).build()));
        userService.deleteUser(id);
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(videoService, refreshTokenRepository, userRepository);
        order.verify(videoService).deleteByUser(id);
        order.verify(refreshTokenRepository).deleteAllByUserId(id);
        order.verify(userRepository).deleteById(id);
    }
}
