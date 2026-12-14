package com.sb.video.streaming.controller;

import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.VideoService;
import com.sb.video.streaming.dto.VideoResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
                    @ApiResponse(responseCode = "500", description = "Internal server error - failed to retrieve users")
            }
    )
    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers(){
        return ResponseEntity.status(HttpStatus.OK).body(userService.getAllUsers());
    }

    @GetMapping("/users/videos")
    public ResponseEntity<?> getAllVideosByUserId(@RequestBody String userId){
        return ResponseEntity.status(HttpStatus.OK).body(videoService.getAllVideosbyUserId(UUID.fromString(userId))
                .stream().map(VideoResponseDTO::from).toList());
    }

    @DeleteMapping("/delete/videos")
    public ResponseEntity<?> deleteAllVideosByUser(@RequestBody String userId) {
        videoService.deleteByUser(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body("Successfully deleted videos");
    }

    @DeleteMapping("/delete/user")
    public ResponseEntity<?> deleteUserByUser(@RequestBody String userId) {
        userService.deleteUser(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body("Successfully deleted user");
    }
}
