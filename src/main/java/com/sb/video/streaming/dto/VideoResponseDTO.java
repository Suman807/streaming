package com.sb.video.streaming.dto;

import com.sb.video.streaming.model.CloudinaryAsset;
import com.sb.video.streaming.model.Video;

import java.time.LocalDate;
import java.util.UUID;

public record VideoResponseDTO(
        UUID id,
        String title,
        String description,
        String contentType,
        CloudinaryAsset cloudinary,
        LocalDate uploadDate,
        UUID userId
) {
    public static VideoResponseDTO from(Video video) {
        return new VideoResponseDTO(
                video.getId(), video.getTitle(), video.getDescription(), video.getContentType(),
                video.getCloudinary(), video.getUploadDate(), video.getUser().getId());
    }
}
