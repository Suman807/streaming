package com.sb.video.streaming.integration.controller;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.model.response.CloudinaryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VideoIntegrationTest extends IntegrationTestSupport {

    @Test
    void uploadPersistsMetadataAndListingIncludesOnlyOwnersVideos() throws Exception {
        User user = createUser(Role.USER);
        User other = createUser(Role.USER);
        createVideo(other, "other-public-id");
        String access = accessToken(user);
        when(cloudinaryService.uploadVideo(any())).thenReturn(
                new CloudinaryResponse("https://example.com/video.mp4", "uploaded-public-id", "asset-1", "ok"));
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1, 2, 3});

        mvc.perform(multipart("/api/v1/videos").file(file).param("title", "Uploaded clip")
                        .param("description", "A test clip")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Uploaded clip"))
                .andExpect(jsonPath("$.userId").value(user.getId().toString()))
                .andExpect(jsonPath("$.user").doesNotExist());
        Video saved = videos.findByUserId(user.getId()).getFirst();
        assertEquals("uploaded-public-id", saved.getCloudinary().getPublicId());
        assertEquals("video/mp4", saved.getContentType());
        assertEquals("A test clip", saved.getDescription());

        mvc.perform(get("/api/v1/videos").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Uploaded clip"))
                .andExpect(jsonPath("$[0].userId").value(user.getId().toString()))
                .andExpect(jsonPath("$[0].user").doesNotExist());
        verify(cloudinaryService).uploadVideo(any());
    }

    @Test
    void emptyListAndInvalidUploadDoNotCallCloudinary() throws Exception {
        User user = createUser(Role.USER);
        String access = accessToken(user);
        mvc.perform(get("/api/v1/videos").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(multipart("/api/v1/videos")
                        .file(new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1}))
                        .param("title", " ").param("description", "description")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isBadRequest());
        assertTrue(videos.findByUserId(user.getId()).isEmpty());
        verifyNoInteractions(cloudinaryService);
    }

    @Test
    void failedCloudinaryUploadReturnsBadGatewayWithoutPersistingVideo() throws Exception {
        User user = createUser(Role.USER);
        when(cloudinaryService.uploadVideo(any())).thenThrow(new IllegalStateException("cloud failure"));

        mvc.perform(multipart("/api/v1/videos")
                        .file(new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1}))
                        .param("title", "clip").param("description", "description")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(user)))
                .andExpect(status().isBadGateway());
        assertTrue(videos.findByUserId(user.getId()).isEmpty());
    }

    @Test
    void uploadRequiresAuthentication() throws Exception {
        mvc.perform(multipart("/api/v1/videos")
                        .file(new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1}))
                        .param("title", "clip").param("description", "description"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(cloudinaryService);
    }
}
