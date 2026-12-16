package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.VideoService;
import com.sb.video.streaming.dto.VideoResponseDTO;
import com.sb.video.streaming.dto.UserDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin")
@Tag(name = "Admin APIs", description = "Administrative video and user endpoints")
public class AdminController {

    private final VideoService videoService;
    private final UserService userService;

    @Operation(
            summary = "Get all videos",
            description = "Retrieve all uploaded video records, including their metadata and stored URLs."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "200", description = "Successfully retrieved list of videos"),
                    @ApiResponse(responseCode = "401", description = "Unauthorized - authentication credentials are missing or invalid"),
                    @ApiResponse(responseCode = "403", description = "Administrator access is required"),
                    @ApiResponse(responseCode = "500", description = "Internal server error - failed to retrieve videos")
            }
    )
    @GetMapping
    public ResponseEntity<?> getAllVideos() {
        return ResponseEntity.status(HttpStatus.OK).body(
                videoService.getAllVideos().stream().map(VideoResponseDTO::from).toList());
    }

    @Operation(
            summary = "Get all users",
            description = "Retrieve a list of all registered users."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "200", description = "Successfully retrieved list of users"),
                    @ApiResponse(responseCode = "401", description = "Unauthorized - authentication credentials are missing or invalid"),
                    @ApiResponse(responseCode = "403", description = "Administrator access is required"),
                    @ApiResponse(responseCode = "500", description = "Internal server error - failed to retrieve users")
            }
    )
    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers(@AuthenticationPrincipal(errorOnInvalidType = true) User admin){
        return ResponseEntity.status(HttpStatus.OK).body(userService.getAllUsers().stream()
                .filter(user -> !Objects.equals(user.getId(), admin.getId()))
                .map(user -> UserDTO.builder().id(user.getId()).username(user.getUsername())
                        .role(user.getRole()).build()).toList());
    }

    @Operation(
            summary = "Get videos by user ID",
            description = "Retrieve all videos uploaded by the user identified by the UUID in the request body."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved the user's videos"),
            @ApiResponse(responseCode = "400", description = "Invalid user ID"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "500", description = "Failed to retrieve the user's videos")
    })
    @GetMapping("/users/videos")
    public ResponseEntity<?> getAllVideosByUserId(@RequestBody String userId){
        return ResponseEntity.status(HttpStatus.OK).body(videoService.getAllVideosbyUserId(UUID.fromString(userId))
                .stream().map(VideoResponseDTO::from).toList());
    }

    @Operation(
            summary = "Delete all videos by user ID",
            description = "Delete all videos uploaded by the user identified by the UUID in the request body."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully deleted the user's videos"),
            @ApiResponse(responseCode = "400", description = "Invalid user ID"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the user's videos")
    })
    @DeleteMapping("/delete/videos")
    public ResponseEntity<?> deleteAllVideosByUser(@RequestBody String userId) {
        videoService.deleteByUser(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body("Successfully deleted videos");
    }

    @Operation(
            summary = "Delete a user by ID",
            description = "Delete the user identified by the UUID in the request body, including their videos and refresh tokens."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully deleted the user"),
            @ApiResponse(responseCode = "400", description = "Invalid user ID"),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the user")
    })
    @DeleteMapping("/delete/user")
    public ResponseEntity<?> deleteUserByUserId(@RequestBody String userId) {
        userService.deleteUser(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body("Successfully deleted user");
    }

    @Operation(
            summary = "Get videos for a user",
            description = "Retrieve videos uploaded by the user identified by the path UUID. Returns an empty list when no videos match."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved the user's videos",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = VideoResponseDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "500", description = "Failed to retrieve the user's videos")
    })
    @GetMapping("/users/{userId}/videos")
    public ResponseEntity<?> getVideosForUser(@PathVariable UUID userId) {
        return ResponseEntity.ok(videoService.getAllVideosbyUserId(userId)
                .stream().map(VideoResponseDTO::from).toList());
    }

    @Operation(
            summary = "Delete a video by ID",
            description = "Delete the video identified by the path UUID."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Successfully deleted the video", content = @Content),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "404", description = "Video not found"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the video")
    })
    @DeleteMapping("/videos/{videoId}")
    public ResponseEntity<Void> deleteVideo(@PathVariable UUID videoId) {
        videoService.delete(videoId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Delete all videos for a user",
            description = "Delete all videos uploaded by the user identified by the path UUID. Succeeds when no videos match."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully deleted the user's videos",
                    content = @Content(mediaType = "text/plain",
                            schema = @Schema(implementation = String.class, example = "Successfully deleted videos"))),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the user's videos")
    })
    @DeleteMapping("/users/{userId}/videos")
    public ResponseEntity<?> deleteVideosForUser(@PathVariable UUID userId) {
        videoService.deleteByUser(userId);
        return ResponseEntity.ok("Successfully deleted videos");
    }

    @Operation(
            summary = "Delete a user and their videos",
            description = "Delete the user identified by the path UUID, including their videos and refresh tokens."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully deleted the user",
                    content = @Content(mediaType = "text/plain",
                            schema = @Schema(implementation = String.class, example = "Successfully deleted user"))),
            @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "403", description = "Administrator access is required"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "500", description = "Failed to delete the user")
    })
    @DeleteMapping("/users/{userId}")
    public ResponseEntity<?> deleteUser(@PathVariable UUID userId) {
        userService.deleteUser(userId);
        return ResponseEntity.ok("Successfully deleted user");
    }
}
