package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.services.RefreshTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Home APIs", description = "Signup & Login APIs")
public class RefreshController {

    private final RefreshTokenService refreshTokenService;

    @Operation(
            summary = "Refresh access and refresh tokens",
            description = "Use the refresh token cookie to issue a new access token and rotate the refresh token cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tokens refreshed successfully"),
            @ApiResponse(responseCode = "401", description = "Refresh token is missing, invalid, revoked, or expired"),
            @ApiResponse(responseCode = "500", description = "Failed to refresh tokens")
    })
    @PostMapping(value = "/refresh")
    public ResponseEntity<TokenResponse> renewRefreshAndAccessToken(@RequestBody(required = false) RefreshTokenRequest refreshTokenRequest, HttpServletRequest request, HttpServletResponse response) {
        TokenResponse tokenResponse = refreshTokenService.renewRefreshToken(refreshTokenRequest, request, response);
        return ResponseEntity.status(HttpStatus.OK).body(tokenResponse);
    }
}
