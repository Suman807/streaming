package com.sb.video.streaming.unit.controller;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.controller.AuthController;
import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.services.CookieService;
import com.sb.video.streaming.services.RefreshTokenService;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.utils.JwtUtils;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test", "cloudinary.api_key=test", "cloudinary.api_secret=test",
        "frontend.url=" + AuthControllerTest.FRONTEND_ORIGIN
})
class AuthControllerTest {
    static final String FRONTEND_ORIGIN = "https://frontend.example.test";

    @Autowired MockMvc mvc;
    @Autowired AuthController controller;
    @MockitoBean AuthenticationManager authenticationManager;
    @MockitoBean UserDetailsService userDetailsService;
    @MockitoBean UserService userService;
    @MockitoBean JwtUtils jwtUtils;
    @MockitoBean RefreshTokenService refreshTokenService;
    @MockitoBean CookieService cookieService;

    @Test
    void validLoginReturnsTokensAndAttachesCookie() throws Exception {
        User user = User.builder().id(UUID.randomUUID()).username("user@example.com")
                .password("encoded").role(Role.USER).build();
        when(userDetailsService.loadUserByUsername(user.getUsername())).thenReturn(user);
        when(userService.getUserByName(user.getUsername())).thenReturn(user);
        when(jwtUtils.generateToken(user.getUsername())).thenReturn("access-token");
        when(jwtUtils.getREFRESH_EXPIRATION_TIME()).thenReturn(3600000L);
        when(jwtUtils.getACCESS_EXPIRATION_TIME()).thenReturn(30000L);
        when(refreshTokenService.createAndSaveRefreshToken(user)).thenReturn("refresh-token");

        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"user@example.com\",\"password\":\"Valid@1234\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.redirectTo").value(FRONTEND_ORIGIN + "/user"))
                .andExpect(jsonPath("$.user.username").value("user@example.com"));

        verify(cookieService).attachRefreshCookie(any(HttpServletResponse.class), eq("refresh-token"), eq(3600));
        verify(cookieService).addNoStoreHeaders(any(HttpServletResponse.class));
    }

    @Test
    void adminLoginReturnsAdminDashboardDestination() throws Exception {
        User admin = User.builder().id(UUID.randomUUID()).username("admin@example.com")
                .password("encoded").role(Role.ADMIN).build();
        when(userDetailsService.loadUserByUsername(admin.getUsername())).thenReturn(admin);
        when(userService.getUserByName(admin.getUsername())).thenReturn(admin);
        when(jwtUtils.generateToken(admin.getUsername())).thenReturn("admin-access-token");
        when(jwtUtils.getREFRESH_EXPIRATION_TIME()).thenReturn(3600000L);
        when(refreshTokenService.createAndSaveRefreshToken(admin)).thenReturn("admin-refresh-token");

        var result = mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin@example.com\",\"password\":\"Valid@1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectTo").value(FRONTEND_ORIGIN + "/admin"))
                .andReturn();

        org.junit.jupiter.api.Assertions.assertNull(result.getRequest().getSession(false));
    }

    @Test
    void frontendOriginCanPreflightLoginWithCredentials() throws Exception {
        mvc.perform(options("/login")
                        .header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void badCredentialsReturnUnauthorized() throws Exception {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));
        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"user@example.com\",\"password\":\"Wrong@1234\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidLoginBodyReturnsBadRequest() throws Exception {
        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"invalid\",\"password\":\"weak\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutWithoutCookieClearsCookie() throws Exception {
        when(refreshTokenService.readRefreshTokenFromRequest(isNull(), any())).thenReturn(Optional.empty());
        org.junit.jupiter.api.Assertions.assertEquals(204, controller.logout(
                new MockHttpServletRequest(), new MockHttpServletResponse()).getStatusCode().value());
        verify(cookieService).clearRefreshCookie(any(HttpServletResponse.class));
        verify(cookieService).addNoStoreHeaders(any(HttpServletResponse.class));
    }

    @Test
    void logoutRevokesStoredRefreshToken() throws Exception {
        RefreshToken stored = RefreshToken.builder().jti("jti-1").revoked(false).build();
        when(refreshTokenService.readRefreshTokenFromRequest(isNull(), any())).thenReturn(Optional.of("token"));
        when(jwtUtils.isRefreshToken("token")).thenReturn(true);
        when(jwtUtils.getJti("token")).thenReturn("jti-1");
        when(refreshTokenService.getByJti("jti-1")).thenReturn(Optional.of(stored));

        org.junit.jupiter.api.Assertions.assertEquals(204, controller.logout(
                new MockHttpServletRequest(), new MockHttpServletResponse()).getStatusCode().value());

        org.junit.jupiter.api.Assertions.assertTrue(stored.isRevoked());
        verify(refreshTokenService).saveRefreshToken(stored);
        verify(cookieService).clearRefreshCookie(any(HttpServletResponse.class));
    }

    @Test
    void logoutRequiresAuthentication() throws Exception {
        mvc.perform(post("/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedLogoutRouteReachesController() throws Exception {
        mvc.perform(post("/logout").with(user("user@example.com")))
                .andExpect(status().isNoContent());
    }
}
