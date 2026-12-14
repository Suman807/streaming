package com.sb.video.streaming.unit.controller;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.exception.VideoUploadException;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.VideoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test", "cloudinary.api_key=test", "cloudinary.api_secret=test"
})
class VideoControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean VideoService videoService;
    @MockitoBean UserService userService;

    @Test
    void listsOnlySignedInUsersVideos() throws Exception {
        User user = user();
        when(videoService.getByUser(user)).thenReturn(List.of());
        mvc.perform(get("/api/v1/videos").with(authenticatedUser(user))).andExpect(status().isOk());
        verify(videoService).getByUser(user);
    }

    @Test
    void uploadsValidMultipartWithPrincipalAsOwner() throws Exception {
        User user = user();
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1, 2});
        when(videoService.save(any(Video.class), eq(file))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(multipart("/api/v1/videos").file(file).param("title", "clip")
                .param("description", "description").with(authenticatedUser(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("clip"));
        verify(videoService).save(any(Video.class), eq(file));
    }

    @Test
    void missingMetadataRejectsUploadBeforeServiceCall() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1});
        mvc.perform(multipart("/api/v1/videos").file(file).with(authenticatedUser(user())))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(videoService);
    }

    @Test
    void nullSaveResultReportsUploadFailure() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1});
        mvc.perform(multipart("/api/v1/videos").file(file).param("title", "clip")
                .param("description", "description").with(authenticatedUser(user())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void cloudUploadFailureReturnsBadGateway() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1});
        when(videoService.save(any(Video.class), eq(file)))
                .thenThrow(new VideoUploadException(new IllegalStateException("cloud failure")));
        mvc.perform(multipart("/api/v1/videos").file(file).param("title", "clip")
                .param("description", "description").with(authenticatedUser(user())))
                .andExpect(status().isBadGateway());
    }

    @Test
    void deleteUsesPrincipalAndRejectsForeignVideo() throws Exception {
        User user = user();
        UUID videoId = UUID.randomUUID();
        mvc.perform(delete("/api/v1/videos/{id}", videoId).with(authenticatedUser(user)))
                .andExpect(status().isNoContent());
        verify(userService).deleteOwnVideo(user.getId(), videoId);

        UUID foreignId = UUID.randomUUID();
        org.mockito.Mockito.doThrow(new AccessDeniedException("foreign video"))
                .when(userService).deleteOwnVideo(user.getId(), foreignId);
        mvc.perform(delete("/api/v1/videos/{id}", foreignId).with(authenticatedUser(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void videoRoutesRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/videos")).andExpect(status().isUnauthorized());
    }

    private User user() {
        return User.builder().id(UUID.randomUUID()).username("owner@example.com")
                .password("unused").role(Role.USER).build();
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor authenticatedUser(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
