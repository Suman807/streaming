package com.sb.video.streaming.integration.controller;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthenticationIntegrationTest extends IntegrationTestSupport {

    @Test
    void registersUserAndRejectsDuplicateOrInvalidRegistration() throws Exception {
        String body = "{\"username\":\"registered@example.com\",\"password\":\"Valid@password1\"}";
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        User registered = users.findByUsername("registered@example.com").orElseThrow();
        assertTrue(passwordEncoder.matches(PASSWORD, registered.getPassword()));
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"invalid\",\"password\":\"weak\"}"))
                .andExpect(status().isBadRequest());
        assertTrue(users.findByUsername("invalid").isEmpty());
    }

    @Test
    void realLoginReturnsRoleDestinationAndAccessTokenWorks() throws Exception {
        User regular = createUser(Role.USER);
        User admin = createUser(Role.ADMIN);
        var regularLogin = login(regular);
        var adminLogin = login(admin);

        assertTrue(json(regularLogin).get("redirectTo").asText().endsWith("/user"));
        assertTrue(json(regularLogin).get("refreshToken") == null);
        assertTrue(json(regularLogin).get("user").get("password") == null);
        assertTrue(json(adminLogin).get("redirectTo").asText().endsWith("/admin"));
        assertTrue(regularLogin.getResponse().getHeader(HttpHeaders.SET_COOKIE).contains("refreshToken="));
        mvc.perform(get("/api/v1/videos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + json(regularLogin).get("accessToken").asText()))
                .andExpect(status().isOk());
        mvc.perform(get("/admin").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + json(adminLogin).get("accessToken").asText()))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsWrongCredentialsAndInvalidLoginBody() throws Exception {
        User user = createUser(Role.USER);
        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user.getUsername() + "\",\"password\":\"Wrong@password1\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bad\",\"password\":\"weak\"}"))
                .andExpect(status().isBadRequest());
        assertTrue(refreshTokens.findAll().isEmpty());
    }

    @Test
    void refreshRotatesTokenAndRejectsReplayAndMissingCookie() throws Exception {
        User user = createUser(Role.USER);
        var login = login(user);
        Cookie originalCookie = refreshCookie(login);
        String oldJti = jwtUtils.getJti(originalCookie.getValue());

        var rotated = mvc.perform(post("/refresh").cookie(originalCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectTo").doesNotExist())
                .andReturn();
        assertTrue(refreshTokens.findByJti(oldJti).orElseThrow().isRevoked());
        assertFalse(refreshTokens.findByJti(jwtUtils.getJti(refreshCookie(rotated).getValue()))
                .orElseThrow().isRevoked());
        mvc.perform(post("/refresh").cookie(originalCookie)).andExpect(status().isUnauthorized());
        mvc.perform(post("/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(post("/refresh").cookie(new Cookie("refreshToken", "invalid")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshTokenAndClearsCookie() throws Exception {
        User user = createUser(Role.USER);
        var login = login(user);
        Cookie cookie = refreshCookie(login);
        String access = json(login).get("accessToken").asText();
        String jti = jwtUtils.getJti(cookie.getValue());

        mvc.perform(post("/logout").cookie(cookie).header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));
        assertTrue(refreshTokens.findByJti(jti).orElseThrow().isRevoked());
        mvc.perform(post("/refresh").cookie(cookie)).andExpect(status().isUnauthorized());
        mvc.perform(post("/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAbsentAndInvalidBearerTokens() throws Exception {
        mvc.perform(get("/api/v1/videos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/videos").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }
}
