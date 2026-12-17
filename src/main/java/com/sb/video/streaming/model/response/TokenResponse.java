package com.sb.video.streaming.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.sb.video.streaming.dto.UserDTO;

public record TokenResponse(
        String accessToken,
        @JsonIgnore String refreshToken,
        long expiresIn,
        String tokenType,
        UserDTO user,
        @JsonInclude(JsonInclude.Include.NON_NULL) String redirectTo
) {
    public static TokenResponse of(String accessToken, String refreshToken, long expiresIn, UserDTO user) {
        return new TokenResponse(accessToken, refreshToken, expiresIn, "Bearer", user, null);
    }

    public static TokenResponse of(String accessToken, String refreshToken, long expiresIn,
                                   UserDTO user, String redirectTo) {
        return new TokenResponse(accessToken, refreshToken, expiresIn, "Bearer", user, redirectTo);
    }
}
