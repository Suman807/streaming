package com.sb.video.streaming.exception;

public class VideoUploadException extends RuntimeException {
    public VideoUploadException(Throwable cause) {
        super("Video upload failed", cause);
    }
}
