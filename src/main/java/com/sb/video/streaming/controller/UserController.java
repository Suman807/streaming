package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.request.ChangePasswordRequest;
import com.sb.video.streaming.model.request.ChangeUsernameRequest;
import com.sb.video.streaming.model.request.CurrentPasswordRequest;
import com.sb.video.streaming.services.CookieService;
import com.sb.video.streaming.services.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "User APIs", description = "Account and video management for the signed-in user")
public class UserController implements UserBaseController {

    private final UserService userService;
    private final CookieService cookieService;

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @Valid @RequestBody CurrentPasswordRequest request,
            HttpServletResponse response) {
        userService.deleteOwnAccount(user.getId(), request.currentPassword());
        clearSession(response);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/videos/{videoId}")
    public ResponseEntity<Void> deleteVideo(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @PathVariable UUID videoId) {
        userService.deleteOwnVideo(user.getId(), videoId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletResponse response) {
        userService.changePassword(user.getId(), request.currentPassword(), request.newPassword());
        clearSession(response);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/username")
    public ResponseEntity<Void> updateUsername(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @Valid @RequestBody ChangeUsernameRequest request,
            HttpServletResponse response) {
        userService.updateUsername(user.getId(), request.username());
        clearSession(response);
        return ResponseEntity.noContent().build();
    }

    private void clearSession(HttpServletResponse response) {
        cookieService.clearRefreshCookie(response);
        cookieService.addNoStoreHeaders(response);
        SecurityContextHolder.clearContext();
    }
}
