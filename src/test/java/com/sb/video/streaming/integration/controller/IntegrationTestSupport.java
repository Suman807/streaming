package com.sb.video.streaming.integration.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sb.video.streaming.model.CloudinaryAsset;
import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.repository.VideoRepository;
import com.sb.video.streaming.services.CloudinaryAsyncService;
import com.sb.video.streaming.services.CloudinaryService;
import com.sb.video.streaming.utils.JwtUtils;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test", "cloudinary.api_key=test", "cloudinary.api_secret=test"
})
abstract class IntegrationTestSupport {
    static final String PASSWORD = "Valid@password1";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository users;
    @Autowired VideoRepository videos;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired BCryptPasswordEncoder passwordEncoder;
    @Autowired JwtUtils jwtUtils;
    @MockitoBean CloudinaryService cloudinaryService;
    @MockitoBean CloudinaryAsyncService cloudinaryAsyncService;

    @BeforeEach
    void clearDatabase() {
        refreshTokens.deleteAllInBatch();
        videos.deleteAllInBatch();
        users.deleteAllInBatch();
    }

    User createUser(Role role) {
        return users.saveAndFlush(User.builder()
                .username(UUID.randomUUID() + "@example.com")
                .password(passwordEncoder.encode(PASSWORD))
                .role(role).build());
    }

    Video createVideo(User owner, String publicId) {
        return videos.saveAndFlush(Video.builder().user(owner).title("video-" + UUID.randomUUID())
                .description("test video")
                .cloudinary(CloudinaryAsset.builder().publicId(publicId).build()).build());
    }

    MvcResult login(User user) throws Exception {
        return mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(user.getUsername(), PASSWORD))))
                .andExpect(status().isOk()).andReturn();
    }

    String accessToken(User user) throws Exception {
        return json(login(user)).get("accessToken").asText();
    }

    Cookie refreshCookie(MvcResult login) throws Exception {
        String setCookie = login.getResponse().getHeader("Set-Cookie");
        if (setCookie == null || !setCookie.startsWith("refreshToken=")) {
            throw new AssertionError("Refresh cookie missing from response");
        }
        return new Cookie("refreshToken", setCookie.split(";", 2)[0].split("=", 2)[1]);
    }

    JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private record LoginRequest(String username, String password) {}
}
