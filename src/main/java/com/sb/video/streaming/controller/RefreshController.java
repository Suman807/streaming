package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.services.RefreshTokenService;
import com.sb.video.streaming.utils.JwtUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Home APIs", description = "Signup & Login APIs")
@RequestMapping("/refresh")
public class RefreshController {

    private final RefreshTokenService refreshTokenService;
    private final JwtUtils jwtUtils;

    @Operation(
            summary = "Refresh access and refresh tokens",
            description = "Use the refresh token cookie to issue a new access token and rotate the refresh token cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tokens refreshed successfully"),
            @ApiResponse(responseCode = "401", description = "Refresh token is missing, invalid, revoked, or expired"),
            @ApiResponse(responseCode = "500", description = "Failed to refresh tokens")
    })
    @PostMapping
    public ResponseEntity<TokenResponse> renewRefreshAndAccessToken(@RequestBody(required = false) RefreshTokenRequest refreshTokenRequest, HttpServletRequest request, HttpServletResponse response) {
        TokenResponse tokenResponse = refreshTokenService.renewRefreshToken(refreshTokenRequest, request, response);
        return ResponseEntity.status(HttpStatus.OK).body(tokenResponse);
    }

    @Operation(
            summary = "Clean up expired and revoked refresh tokens",
            description = "Use a valid refresh token cookie to start asynchronous cleanup of the caller's expired or revoked refresh tokens."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Refresh token cleanup started",
                    content = @Content(mediaType = "text/plain",
                            schema = @Schema(implementation = String.class),
                            examples = @ExampleObject(name = "cleanupStarted",
                                    value = "Successfully deleted expired and revoked refresh tokens"))),
            @ApiResponse(responseCode = "401", description = "Refresh token is missing, invalid, revoked, or expired"),
            @ApiResponse(responseCode = "500", description = "Failed to process the refresh token cleanup request")
    })
    @DeleteMapping
    public ResponseEntity<?> deleteExpiredAndRevokedRefreshToken(@RequestBody(required = false) RefreshTokenRequest refreshTokenRequest, HttpServletRequest request) {
        refreshTokenService.deleteExpiredAndRevokedRefreshToken(refreshTokenRequest, request);
        return ResponseEntity.ok("Successfully deleted expired and revoked refresh tokens");
    }
}
