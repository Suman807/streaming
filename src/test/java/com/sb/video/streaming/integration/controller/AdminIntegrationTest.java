package com.sb.video.streaming.integration.controller;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminIntegrationTest extends IntegrationTestSupport {

    @Test
    void adminListsUsersAndVideosIncludingOneUsersVideos() throws Exception {
        User admin = createUser(Role.ADMIN);
        User owner = createUser(Role.USER);
        User other = createUser(Role.USER);
        Video owned = createVideo(owner, "owned-public-id");
        createVideo(other, "other-public-id");
        String access = accessToken(admin);

        mvc.perform(get("/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].password").doesNotExist());
        mvc.perform(get("/admin").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].user").doesNotExist());
        mvc.perform(get("/admin/users/{userId}/videos", owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(owned.getId().toString()))
                .andExpect(jsonPath("$[0].userId").value(owner.getId().toString()));
        mvc.perform(get("/admin/users/videos").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.TEXT_PLAIN).content(UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void adminListsVideosForRequestedUser() throws Exception {
        User admin = createUser(Role.ADMIN);
        User owner = createUser(Role.USER);
        createVideo(owner, "owned-public-id");

        mvc.perform(get("/admin/users/videos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(admin))
                        .contentType(MediaType.TEXT_PLAIN).content(owner.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void adminDeletesOnlyRequestedUsersVideosAndThenUser() throws Exception {
        User admin = createUser(Role.ADMIN);
        User owner = createUser(Role.USER);
        User other = createUser(Role.USER);
        Video deleted = createVideo(owner, "deleted-public-id");
        Video retained = createVideo(other, "retained-public-id");
        String access = accessToken(admin);

        mvc.perform(delete("/admin/users/{userId}/videos", owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk());
        assertFalse(videos.existsById(deleted.getId()));
        assertTrue(videos.existsById(retained.getId()));
        assertTrue(users.existsById(owner.getId()));

        Video another = createVideo(owner, "another-public-id");
        var ownerLogin = login(owner);
        mvc.perform(delete("/admin/users/{userId}", owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk());
        assertFalse(users.existsById(owner.getId()));
        assertFalse(videos.existsById(another.getId()));
        assertTrue(refreshTokens.findByJti(jwtUtils.getJti(refreshCookie(ownerLogin).getValue())).isEmpty());
        assertTrue(users.existsById(other.getId()));
        assertTrue(videos.existsById(retained.getId()));
    }

    @Test
    void adminCanDeleteOneVideoWithoutRemovingOtherUploads() throws Exception {
        User admin = createUser(Role.ADMIN);
        User owner = createUser(Role.USER);
        Video target = createVideo(owner, "target-public-id");
        Video retained = createVideo(owner, "retained-public-id");

        mvc.perform(delete("/admin/videos/{videoId}", target.getId()))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/admin/videos/{videoId}", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(owner)))
                .andExpect(status().isForbidden());
        assertTrue(videos.existsById(target.getId()));

        String access = accessToken(admin);
        mvc.perform(delete("/admin/videos/{videoId}", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isNoContent());
        assertFalse(videos.existsById(target.getId()));
        assertTrue(videos.existsById(retained.getId()));
        mvc.perform(delete("/admin/videos/{videoId}", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminRoutesRejectAnonymousAndUserTokensAndUserRoutesRejectAdmin() throws Exception {
        User admin = createUser(Role.ADMIN);
        User user = createUser(Role.USER);
        mvc.perform(get("/admin")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(user)))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/user/username").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new@example.com\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRejectsMalformedIdsAndMissingUser() throws Exception {
        User admin = createUser(Role.ADMIN);
        String access = accessToken(admin);
        mvc.perform(get("/admin/users/videos").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.TEXT_PLAIN).content("not-a-uuid"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/admin/delete/videos").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.TEXT_PLAIN).content("not-a-uuid"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/admin/delete/user").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.TEXT_PLAIN).content(UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }
}
