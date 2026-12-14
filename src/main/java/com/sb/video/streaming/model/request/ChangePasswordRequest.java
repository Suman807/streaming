package com.sb.video.streaming.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Current password must not be blank") String currentPassword,
        @NotBlank(message = "Password must not be blank")
        @Size(min = 9, message = "Password must be at least 9 characters long")
        @Pattern(regexp = "(?s).*[\\p{P}\\p{S}].*", message = "Password must contain at least one special character")
        String newPassword
) {
}
