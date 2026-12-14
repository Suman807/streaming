package com.sb.video.streaming.model.request;

import jakarta.validation.constraints.NotBlank;

public record CurrentPasswordRequest(
        @NotBlank(message = "Current password must not be blank") String currentPassword
) {
}
