package com.sb.video.streaming.controller;

import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.services.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Home APIs", description = "Signup & Login APIs")
public class RegisterController {

    private final UserService userService;

    @Operation(
            summary = "Register a user",
            description = "Create a user account with a username and password."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "User registered successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid registration data"),
            @ApiResponse(responseCode = "409", description = "Username is already in use"),
            @ApiResponse(responseCode = "500", description = "Failed to register the user")
    })
    @PostMapping( "/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterUserDTO UserDto) {
        userService.registerUser(UserDto);
        return ResponseEntity.status(HttpStatus.CREATED).body("User registered successfully");
    }
}
