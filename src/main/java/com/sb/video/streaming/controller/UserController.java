package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.request.ChangePasswordRequest;
import com.sb.video.streaming.model.request.ChangeUsernameRequest;
import com.sb.video.streaming.model.request.CurrentPasswordRequest;
import com.sb.video.streaming.services.CookieService;
import com.sb.video.streaming.services.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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

    @Operation(
            summary = "Delete own account",
            description = "Delete the signed-in user's account after verifying the current password, then clear the refresh cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Account deleted successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request data"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Current password is incorrect or user access is required"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the account")
    })
    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @Valid @RequestBody CurrentPasswordRequest request,
            HttpServletResponse response) {
        userService.deleteOwnAccount(user.getId(), request.currentPassword());
        clearSession(response);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Delete own video",
            description = "Delete a video owned by the signed-in user."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Video deleted successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid video ID"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Video is not owned by the user or user access is required"),
            @ApiResponse(responseCode = "404", description = "Video not found"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the video")
    })
    @DeleteMapping("/videos/{videoId}")
    public ResponseEntity<Void> deleteVideo(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @PathVariable UUID videoId) {
        userService.deleteOwnVideo(user.getId(), videoId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Change own password",
            description = "Verify the current password, set a new password, revoke refresh tokens, and clear the refresh cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Password changed successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request data"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Current password is incorrect or user access is required"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "500", description = "Failed to change the password")
    })
    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal(errorOnInvalidType = true) User user,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletResponse response) {
        userService.changePassword(user.getId(), request.currentPassword(), request.newPassword());
        clearSession(response);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Change own username",
            description = "Update the signed-in user's username and clear the refresh cookie. A changed username also revokes refresh tokens."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Username updated successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request data"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "User access is required"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "409", description = "Username is already in use"),
            @ApiResponse(responseCode = "500", description = "Failed to update the username")
    })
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
