package com.sb.video.streaming.services.impl;

import com.sb.video.streaming.dto.UserDTO;
import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.request.RefreshTokenRequest;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.services.RefreshTokenAsyncService;
import com.sb.video.streaming.services.RefreshTokenService;
import com.sb.video.streaming.utils.JwtUtils;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtUtils jwtUtils;
    private final CookieServiceImpl cookieService;
    private final ModelMapper modelMapper;
    private final RefreshTokenAsyncService refreshTokenAsyncService;

    @Override
    public String createAndSaveRefreshToken(User user) {
        String jti = UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .jti(jti)
                .user(user)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusMillis(jwtUtils.getREFRESH_EXPIRATION_TIME()))
                .build();

        refreshTokenRepository.save(refreshToken);

        Claims claims = Jwts.claims()
                .add("userId", user.getId())
                .build();

        return jwtUtils.generateRefreshToken(claims, jti, user.getUsername());
    }

    @Override
    public Optional<String> readRefreshTokenFromRequest(RefreshTokenRequest refreshTokenRequest, HttpServletRequest request) {
        if(request.getCookies() != null) {
            Optional<String> fromCookie = Arrays.stream(request.getCookies())
                    .filter(cookie -> cookieService.getRefreshCookieName().equals(cookie.getName()))
                    .map(Cookie::getValue)
                    .filter(v -> v != null && !v.isBlank())
                    .findFirst();

            if(fromCookie.isPresent()) {
                return fromCookie; //returns Refresh token from cookie.
            }
        }
        return Optional.empty();
    }

    @Override
    @Transactional
    public TokenResponse renewRefreshToken(RefreshTokenRequest refreshTokenRequest,HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = readRefreshTokenFromRequest(refreshTokenRequest, request).orElseThrow(
                () -> new BadCredentialsException("Refresh token could not be found")
        );

        RefreshToken storedRefreshToken = performValidation(refreshToken);

        //rotate the refresh token
        storedRefreshToken.setRevoked(true);
        String newJti = UUID.randomUUID().toString();
        storedRefreshToken.setReplacedToken(newJti);
        //update existing refresh token after being revoked
        saveRefreshToken(storedRefreshToken);

        User user = storedRefreshToken.getUser();

        var newRefreshTokenObject = RefreshToken.builder()
                .jti(newJti)
                .user(user)
                .revoked(false)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusMillis(jwtUtils.getREFRESH_EXPIRATION_TIME()))
                .build();

        //store new refresh token
        saveRefreshToken(newRefreshTokenObject);

        //generate new Access and Refresh token
        String newAccessToken = jwtUtils.generateToken(user.getUsername());
        Claims claims = Jwts.claims()
                .add("userId", user.getId())
                .build();
        String newRefreshToken = jwtUtils.generateRefreshToken(claims,newRefreshTokenObject.getJti(),user.getUsername());

        //use cookie service to attach refresh token in cookie
        cookieService.attachRefreshCookie(response, newRefreshToken, Math.toIntExact(TimeUnit.MILLISECONDS.toSeconds(
                jwtUtils.getREFRESH_EXPIRATION_TIME()
        )));

        cookieService.addNoStoreHeaders(response);

        //using UserDTO class to fix the hibernate proxy issue for lazy-loaded object
        UserDTO userDTO = modelMapper.map(user, UserDTO.class);

        return TokenResponse.of(newAccessToken, newRefreshToken, jwtUtils.getACCESS_EXPIRATION_TIME(), userDTO);
    }

    @Override
    public void deleteExpiredAndRevokedRefreshToken(RefreshTokenRequest refreshTokenRequest, HttpServletRequest request){
        String refreshToken = readRefreshTokenFromRequest(refreshTokenRequest, request).orElseThrow(() ->
                new BadCredentialsException("Refresh token could not be found"));

        RefreshToken storedRefreshToken = performValidation(refreshToken);

        refreshTokenAsyncService.deleteExpiredAndRevokedTokensAsync(storedRefreshToken.getUser().getId());
    }

    @Override
    public Optional<RefreshToken> getById(String id) {
        return refreshTokenRepository.findById(UUID.fromString(id));
    }

    @Override
    public Optional<RefreshToken> getByJti(String jti) {
        return  refreshTokenRepository.findByJti(jti);
    }

    @Override
    public void saveRefreshToken(RefreshToken refreshToken) {
        refreshTokenRepository.save(refreshToken);
    }

    private RefreshToken performValidation(String refreshToken) {
        if (!jwtUtils.isRefreshToken(refreshToken)) throw new BadCredentialsException("Invalid refresh token");

        String jti = jwtUtils.getJti(refreshToken);
        UUID userId = UUID.fromString(jwtUtils.getUserId(refreshToken));
        RefreshToken storedRefreshToken = getByJti(jti).orElseThrow(() -> new BadCredentialsException("Refresh token not found in DB"));

        if (storedRefreshToken.isRevoked()){
            throw new BadCredentialsException("Refresh token revoked");
        }

        if (storedRefreshToken.getExpiresAt().isBefore(Instant.now())){
            throw new BadCredentialsException("Refresh token expired");
        }

        if(!storedRefreshToken.getUser().getId().equals(userId)){
            throw new BadCredentialsException("Refresh token doesn't belong to this User");
        }

        return storedRefreshToken;
    }
}
