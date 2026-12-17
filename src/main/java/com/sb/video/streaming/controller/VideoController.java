package com.sb.video.streaming.controller;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.payload.CustomMessage;
import com.sb.video.streaming.dto.VideoUploadDTO;
import com.sb.video.streaming.dto.VideoResponseDTO;
import com.sb.video.streaming.dto.VideoPage;
import com.sb.video.streaming.pagination.CursorPageRequest;
import com.sb.video.streaming.pagination.CursorPageRequest.Scope;
import com.sb.video.streaming.pagination.PageParameters;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.VideoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;


@Slf4j
@RestController
@CrossOrigin(origins = "${frontend.url}", allowCredentials = "true")
@Tag(name = "Video APIs", description = "APIs related to video upload and retrieval")
@RequiredArgsConstructor
public class VideoController implements VideoBaseController{

    private final VideoService videoService;
    private final UserService userService;

    @Operation(
        summary = "Get own videos",
        description = "Retrieve the signed-in user's uploaded videos and their metadata. Supply pageSize or pageToken to receive a paginated response."
    )
    @ApiResponses(
        value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved the user's videos",
                content = @Content(mediaType = "application/json",
                        schema = @Schema(oneOf = {VideoResponseDTO[].class, VideoPage.class}))),
            @ApiResponse(responseCode = "400", description = "Invalid pageSize or pageToken"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "500", description = "Failed to retrieve the user's videos")
        }
    )
    @GetMapping
    public ResponseEntity<?> getVideosOfUser(@AuthenticationPrincipal(errorOnInvalidType = true) User user,
                                             @ParameterObject @ModelAttribute PageParameters parameters) {
        if (parameters.requested()) {
            return ResponseEntity.ok(videoService.getVideoPage(
                    CursorPageRequest.from(parameters, Scope.OWN_VIDEOS, user.getId(), user.getId())));
        }
        return ResponseEntity.status(HttpStatus.OK).body(
                videoService.getByUser(user).stream().map(VideoResponseDTO::from).toList());
    }

    @Operation(
        summary = "Upload a video",
        description = "Upload a video file along with metadata (title and description). The file will be processed and stored in the system."
    )
    @ApiResponses(
        value = {
            @ApiResponse(responseCode = "200", description = "Video uploaded and saved successfully"),
            @ApiResponse(responseCode = "400", description = "Bad request - missing or invalid file, title, or description parameters"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - authentication credentials are missing or invalid"),
            @ApiResponse(responseCode = "429", description = "Local upload rate limit reached"),
            @ApiResponse(responseCode = "502", description = "Cloudinary video upload failed"),
            @ApiResponse(responseCode = "500", description = "Internal server error - video upload or storage process failed")
        }
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
        description = "Video upload request containing file and metadata",
        required = true,
        content = @Content(
            mediaType = "multipart/form-data",
            schema = @Schema(
                implementation = VideoUploadDTO.class,
                description = "Contains the video file (MultipartFile), title, and description"
            )
        )
    )
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<?> create(@Valid @ModelAttribute VideoUploadDTO videoUploadDTO,
                                    @AuthenticationPrincipal(errorOnInvalidType = true) User user) {

        Video video = Video.builder()
                .title(videoUploadDTO.getTitle())
                .description(videoUploadDTO.getDescription())
                .uploadDate(LocalDate.now())
                .user(user)
                .build();

        Video savedVideo = videoService.save(video, videoUploadDTO.getFile());

        if (savedVideo != null) {
            log.info("Video uploaded successfully: {}", savedVideo.getTitle());
            return ResponseEntity.status(HttpStatus.OK).body(VideoResponseDTO.from(savedVideo));

        } else {
            log.error("Video upload failed for title: {}", video.getTitle());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(CustomMessage.builder()
                            .message("Video upload failed").success(false)
                            .build());
        }

    }

    @Operation(
        summary = "Delete own video",
        description = "Delete a video owned by the signed-in user."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "Video deleted successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid video ID"),
        @ApiResponse(responseCode = "401", description = "Authentication credentials are missing or invalid"),
        @ApiResponse(responseCode = "403", description = "Video is not owned by the user"),
        @ApiResponse(responseCode = "404", description = "Video not found"),
        @ApiResponse(responseCode = "500", description = "Failed to delete the video")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVideo(@PathVariable UUID id,
                                            @AuthenticationPrincipal(errorOnInvalidType = true) User user) {
        userService.deleteOwnVideo(user.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
