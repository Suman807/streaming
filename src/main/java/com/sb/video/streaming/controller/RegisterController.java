package com.sb.video.streaming.controller;

import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.services.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RegisterController {

    private final UserService userService;

    @PostMapping( "/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterUserDTO UserDto) {
        userService.registerUser(UserDto);
        return ResponseEntity.status(HttpStatus.CREATED).body("User registered successfully");
    }
}
