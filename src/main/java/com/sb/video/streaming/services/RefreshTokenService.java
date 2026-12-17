package com.sb.video.streaming.services;

import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Optional;

public interface RefreshTokenService {
    //create and save refresh token in the database
    String createAndSaveRefreshToken(User user);

    //read refresh token from request header or body
    Optional<String> readRefreshTokenFromRequest(RefreshTokenRequest refreshTokenRequest, HttpServletRequest request);

    //renew refresh token
    TokenResponse renewRefreshToken(RefreshTokenRequest refreshTokenRequest, HttpServletRequest request, HttpServletResponse response);

    //To get Refresh token by Id from DB
    Optional<RefreshToken> getById(String id);

    //To get refresh token by jti from DB
    Optional<RefreshToken> getByJti(String jti);

    //save in DB
    void saveRefreshToken(RefreshToken refreshToken);

    //delete the Expired and Revoked refresh token
    void deleteExpiredAndRevokedRefreshToken(RefreshTokenRequest refreshTokenRequest, HttpServletRequest request);
}
