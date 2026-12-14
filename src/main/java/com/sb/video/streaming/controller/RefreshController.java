package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.services.RefreshTokenService;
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
public class RefreshController {

    private final RefreshTokenService refreshTokenService;

    @PostMapping(value = "/refresh")
    public ResponseEntity<TokenResponse> renewRefreshAndAccessToken(@RequestBody(required = false) RefreshTokenRequest refreshTokenRequest, HttpServletRequest request, HttpServletResponse response) {
        TokenResponse tokenResponse = refreshTokenService.renewRefreshToken(refreshTokenRequest, request, response);
        return ResponseEntity.status(HttpStatus.OK).body(tokenResponse);
    }
}
