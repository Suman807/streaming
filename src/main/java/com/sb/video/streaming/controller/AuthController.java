package com.sb.video.streaming.controller;

import com.sb.video.streaming.config.RoleDashboardRedirectResolver;
import com.sb.video.streaming.dto.UserDTO;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.response.TokenResponse;
import com.sb.video.streaming.services.CookieService;
import com.sb.video.streaming.services.RefreshTokenService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.*;
import com.sb.video.streaming.dto.UserLoginDTO;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.utils.JwtUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.TimeUnit;

@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "Home APIs", description = "Signup & Login APIs")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final UserService userService;
    private final JwtUtils jwtUtils;
    private final RefreshTokenService refreshTokenService;
    private final CookieService cookieService;
    private final ModelMapper modelMapper;
    private final RoleDashboardRedirectResolver roleDashboardRedirectResolver;

    @Operation(
            summary = "Log in",
            description = "Authenticate with a username and password, return an access token, and set a refresh token cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Logged in successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid login request data"),
            @ApiResponse(responseCode = "401", description = "Invalid username or password")
    })
    @CrossOrigin(origins = "${frontend.url}", allowCredentials = "true")
    @PostMapping( "/login")
    public ResponseEntity<?> login(@Valid @RequestBody UserLoginDTO user, HttpServletResponse  response) {
       try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(user.getUsername(), user.getPassword()));
            User userDetails = (User) userDetailsService.loadUserByUsername(user.getUsername());
            String accessToken = jwtUtils.generateToken(userDetails.getUsername());
            String refreshToken = refreshTokenService.createAndSaveRefreshToken(userDetails);
            log.info("User logged in successfully: {}", userService.getUserByName(userDetails.getUsername()).getId());

            //use cookie service to attach refresh token in cookie
            cookieService.attachRefreshCookie(response, refreshToken, Math.toIntExact(TimeUnit.MILLISECONDS.toSeconds(
                    jwtUtils.getREFRESH_EXPIRATION_TIME()
            )));

            cookieService.addNoStoreHeaders(response);

            UserDTO userDTO = modelMapper.map(userDetails, UserDTO.class);

            TokenResponse tokenResponse = TokenResponse.of(accessToken, refreshToken,
                    jwtUtils.getACCESS_EXPIRATION_TIME(), userDTO,
                    roleDashboardRedirectResolver.redirectTo(userDetails.getRole()));
            return ResponseEntity.status(HttpStatus.OK).body(tokenResponse);
       } catch (Exception e) {
            log.warn("Failed to authenticate user: {}", user.getUsername());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid username or password");
       }
        
    }

    @Operation(
            summary = "Log out",
            description = "Revoke the refresh token from the request cookie when present and clear the cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Logged out successfully"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "500", description = "Failed to log out")
    })
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        //getting from cookie
        refreshTokenService.readRefreshTokenFromRequest(null , request).ifPresent(refreshToken -> {
                try {
                    if (jwtUtils.isRefreshToken(refreshToken)) {
                        String jti = jwtUtils.getJti(refreshToken);
                        //getting from DB
                        refreshTokenService.getByJti(jti).ifPresent(token -> {
                            token.setRevoked(true);
                            refreshTokenService.saveRefreshToken(token);
                        });
                    }
                }catch (JwtException ignored) {

                }
        });

        cookieService.clearRefreshCookie(response);
        cookieService.addNoStoreHeaders(response);
        SecurityContextHolder.clearContext();
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

}
