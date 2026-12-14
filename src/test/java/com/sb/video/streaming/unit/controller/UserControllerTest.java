package com.sb.video.streaming.unit.controller;

import com.sb.video.streaming.exception.ResourceAlreadyExistsException;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.services.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.NoSuchElementException;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test",
        "cloudinary.api_key=test",
        "cloudinary.api_secret=test"
})
class UserControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean UserService userService;

    private final UUID userId = UUID.randomUUID();

    @Test
    void deleteAccountUsesPrincipalAndClearsCookie() throws Exception {
        mockMvc.perform(delete("/user")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Old@password1\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));

        verify(userService).deleteOwnAccount(userId, "Old@password1");
    }

    @Test
    void deleteVideoUsesPrincipalForUserRoute() throws Exception {
        UUID videoId = UUID.randomUUID();

        mockMvc.perform(delete("/user/videos/{videoId}", videoId).with(authenticatedUser()))
                .andExpect(status().isNoContent());

        verify(userService).deleteOwnVideo(userId, videoId);
    }

    @Test
    void deleteVideoUsesPrincipalForExistingVideoRoute() throws Exception {
        UUID videoId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/videos/{id}", videoId).with(authenticatedUser()))
                .andExpect(status().isNoContent());

        verify(userService).deleteOwnVideo(userId, videoId);
    }

    @Test
    void changePasswordUsesPrincipalAndClearsCookie() throws Exception {
        mockMvc.perform(patch("/user/password")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Old@password1\",\"newPassword\":\"New@password1\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        verify(userService).changePassword(userId, "Old@password1", "New@password1");
    }

    @Test
    void updateUsernameUsesPrincipalAndClearsCookie() throws Exception {
        mockMvc.perform(patch("/user/username")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new@example.com\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        verify(userService).updateUsername(userId, "new@example.com");
    }

    @Test
    void invalidNewPasswordReturnsBadRequest() throws Exception {
        mockMvc.perform(patch("/user/password")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Old@password1\",\"newPassword\":\"weak\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    void invalidUsernameReturnsBadRequest() throws Exception {
        mockMvc.perform(patch("/user/username")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    void incorrectCurrentPasswordReturnsForbidden() throws Exception {
        doThrow(new AccessDeniedException("Current password is incorrect"))
                .when(userService).deleteOwnAccount(userId, "wrong-password");

        mockMvc.perform(delete("/user")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-password\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void foreignVideoReturnsForbidden() throws Exception {
        UUID videoId = UUID.randomUUID();
        doThrow(new AccessDeniedException("Video does not belong to this user"))
                .when(userService).deleteOwnVideo(userId, videoId);

        mockMvc.perform(delete("/user/videos/{videoId}", videoId).with(authenticatedUser()))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingVideoReturnsNotFound() throws Exception {
        UUID videoId = UUID.randomUUID();
        doThrow(new NoSuchElementException("Video not found"))
                .when(userService).deleteOwnVideo(userId, videoId);

        mockMvc.perform(delete("/user/videos/{videoId}", videoId).with(authenticatedUser()))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateUsernameReturnsConflict() throws Exception {
        doThrow(new ResourceAlreadyExistsException("user already exists"))
                .when(userService).updateUsername(userId, "taken@example.com");

        mockMvc.perform(patch("/user/username")
                        .with(authenticatedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"taken@example.com\"}"))
                .andExpect(status().isConflict());
    }

    private RequestPostProcessor authenticatedUser() {
        User user = User.builder()
                .id(userId)
                .username("current@example.com")
                .password("unused")
                .role(Role.USER)
                .build();
        return authentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
