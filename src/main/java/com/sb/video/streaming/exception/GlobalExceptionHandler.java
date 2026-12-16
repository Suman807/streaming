package com.sb.video.streaming.exception;

import java.time.LocalDateTime;
import java.util.Map;

import com.sb.video.streaming.pagination.InvalidPageRequestException;
import com.sb.video.streaming.payload.CustomMessage;
import io.jsonwebtoken.JwtException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.NoSuchElementException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<?> handleUploadRateLimit() {
        return uploadError(HttpStatus.TOO_MANY_REQUESTS, "UPLOAD_RATE_LIMITED",
                "Video upload rate limit reached. Try again shortly.");
    }

    @ExceptionHandler(ResourceAlreadyExistsException.class)
    public ResponseEntity<?> handleResourceAlreadyExistsException(ResourceAlreadyExistsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                CustomMessage.builder()
                        .message(ex.getMessage())
                        .success(false)
                        .build()
        );
    }

    @ExceptionHandler(VideoUploadException.class)
    public ResponseEntity<?> handleUploadFailure() {
        return uploadError(HttpStatus.BAD_GATEWAY, "VIDEO_UPLOAD_FAILED", "Video upload failed");
    }

    @ExceptionHandler({BadCredentialsException.class, JwtException.class})
    public ResponseEntity<?> handleInvalidToken() {
        return uploadError(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Refresh token is invalid or expired");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleValidationFailure(MethodArgumentNotValidException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                CustomMessage.builder()
                        .message("Invalid request data " + ex.getBindingResult().getFieldError().getDefaultMessage())
                        .success(false)
                        .build()
        );
    }

    @ExceptionHandler(InvalidPageRequestException.class)
    public ResponseEntity<CustomMessage> handleInvalidPageRequest(InvalidPageRequestException ex) {
        return ResponseEntity.badRequest()
                .body(CustomMessage.builder().message(ex.getMessage()).success(false).build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleDeletionFailureInSupabase(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                CustomMessage.builder()
                        .message("Deletion failed " + ex.getMessage())
                        .success(false)
                        .build()
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<?> handleForbiddenOperation(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                CustomMessage.builder().message(ex.getMessage()).success(false).build());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<?> handleMissingResource(NoSuchElementException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                CustomMessage.builder().message(ex.getMessage()).success(false).build());
    }

    private ResponseEntity<?> uploadError(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(Map.of(
                "error", code, "message", message, "timestamp", LocalDateTime.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleAllExceptions(Exception ex) {
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(
                Map.of(
                "error", "INTERNAL_ERROR",
                "message", ex.getMessage(),
                "timestamp", LocalDateTime.now()
                )
            );
    }
}
