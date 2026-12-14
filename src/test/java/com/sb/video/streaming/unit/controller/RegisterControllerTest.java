package com.sb.video.streaming.unit.controller;

import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.exception.ResourceAlreadyExistsException;
import com.sb.video.streaming.services.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test", "cloudinary.api_key=test", "cloudinary.api_secret=test"
})
class RegisterControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserService userService;

    @Test
    void registersValidUser() throws Exception {
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"new@example.com\",\"password\":\"Valid@1234\"}"))
                .andExpect(status().isCreated());
        verify(userService).registerUser(any(RegisterUserDTO.class));
    }

    @Test
    void rejectsInvalidBodyBeforeCallingService() throws Exception {
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"invalid\",\"password\":\"weak\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void duplicateUsernameReturnsConflict() throws Exception {
        doThrow(new ResourceAlreadyExistsException("user already exists"))
                .when(userService).registerUser(any(RegisterUserDTO.class));
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"new@example.com\",\"password\":\"Valid@1234\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }
}
