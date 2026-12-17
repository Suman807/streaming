package com.sb.video.streaming.unit.controller;

import com.sb.video.streaming.dto.UserDTO;
import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.services.RefreshTokenService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test", "cloudinary.api_key=test", "cloudinary.api_secret=test"
})
class RefreshControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean RefreshTokenService refreshTokenService;

    @Test
    void refreshesWithoutBodyUsingCookie() throws Exception {
        when(refreshTokenService.renewRefreshToken(isNull(), any(), any()))
                .thenReturn(TokenResponse.of("access", "refresh", 30000, new UserDTO()));
        mvc.perform(post("/refresh")).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(jsonPath("$.redirectTo").doesNotExist());
    }

    @Test
    void missingOrInvalidRefreshTokenReturnsUnauthorized() throws Exception {
        when(refreshTokenService.renewRefreshToken(any(RefreshTokenRequest.class), any(), any()))
                .thenThrow(new BadCredentialsException("Refresh token could not be found"));
        mvc.perform(post("/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"invalid\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cleanupDelegatesCookieValidationWithoutRequiringABody() throws Exception {
        mvc.perform(delete("/refresh").cookie(new Cookie("refreshToken", "refresh")))
                .andExpect(status().isOk())
                .andExpect(content().string("Successfully deleted expired and revoked refresh tokens"));

        verify(refreshTokenService).deleteExpiredAndRevokedRefreshToken(isNull(), argThat(request ->
                "refresh".equals(request.getCookies()[0].getValue())));
    }
}
