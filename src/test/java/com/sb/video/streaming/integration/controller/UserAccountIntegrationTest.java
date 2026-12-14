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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserAccountIntegrationTest extends IntegrationTestSupport {

    @Test
    void passwordChangePersistsNewHashAndInvalidatesRefreshToken() throws Exception {
        User user = createUser(Role.USER);
        var login = login(user);
        String access = json(login).get("accessToken").asText();
        var cookie = refreshCookie(login);

        mvc.perform(patch("/user/password").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Valid@password1\",\"newPassword\":\"Changed@password1\"}"))
                .andExpect(status().isNoContent());
        assertTrue(passwordEncoder.matches("Changed@password1", users.findById(user.getId()).orElseThrow().getPassword()));
        assertTrue(refreshTokens.findByJti(jwtUtils.getJti(cookie.getValue())).isEmpty());
        mvc.perform(postLogin(user.getUsername(), PASSWORD)).andExpect(status().isUnauthorized());
        mvc.perform(postLogin(user.getUsername(), "Changed@password1")).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/refresh").cookie(cookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usernameChangePersistsAndInvalidatesRefreshToken() throws Exception {
        User user = createUser(Role.USER);
        var login = login(user);
        String oldUsername = user.getUsername();
        String newUsername = "renamed-" + UUID.randomUUID() + "@example.com";

        mvc.perform(patch("/user/username").header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + json(login).get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + newUsername + "\"}"))
                .andExpect(status().isNoContent());
        assertTrue(users.findByUsername(newUsername).isPresent());
        assertTrue(users.findByUsername(oldUsername).isEmpty());
        assertTrue(refreshTokens.findByJti(jwtUtils.getJti(refreshCookie(login).getValue())).isEmpty());
        mvc.perform(postLogin(newUsername, PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void accountDeletionRemovesOwnedRows() throws Exception {
        User user = createUser(Role.USER);
        User other = createUser(Role.USER);
        Video owned = createVideo(user, "owned-public-id");
        Video retained = createVideo(other, "other-public-id");
        var login = login(user);

        mvc.perform(delete("/user").header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + json(login).get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Valid@password1\"}"))
                .andExpect(status().isNoContent());
        assertFalse(users.existsById(user.getId()));
        assertFalse(videos.existsById(owned.getId()));
        assertTrue(videos.existsById(retained.getId()));
        assertTrue(refreshTokens.findByJti(jwtUtils.getJti(refreshCookie(login).getValue())).isEmpty());
    }

    @Test
    void bothVideoDeletionRoutesEnforceOwnershipAndMissingVideo() throws Exception {
        User user = createUser(Role.USER);
        User other = createUser(Role.USER);
        Video owned = createVideo(user, "owned-public-id");
        Video foreign = createVideo(other, "foreign-public-id");
        String access = accessToken(user);

        mvc.perform(delete("/user/videos/{id}", foreign.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/user/videos/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/user/videos/{id}", owned.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isNoContent());
        assertFalse(videos.existsById(owned.getId()));
        assertTrue(videos.existsById(foreign.getId()));

        Video another = createVideo(user, "another-public-id");
        mvc.perform(delete("/api/v1/videos/{id}", another.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isNoContent());
        assertFalse(videos.existsById(another.getId()));
    }

    @Test
    void rejectsWrongPasswordDuplicateUsernameAndInvalidBodies() throws Exception {
        User user = createUser(Role.USER);
        User other = createUser(Role.USER);
        var login = login(user);
        String access = json(login).get("accessToken").asText();

        mvc.perform(delete("/user").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/user/username").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + other.getUsername() + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/user/username").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"invalid\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/user/password").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Valid@password1\",\"newPassword\":\"weak\"}"))
                .andExpect(status().isBadRequest());
        assertTrue(users.existsById(user.getId()));
        assertTrue(refreshTokens.findByJti(jwtUtils.getJti(refreshCookie(login).getValue())).isPresent());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postLogin(String username, String password) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }
}
