package com.sb.video.streaming.model.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ChangeUsernameRequest(
        @NotBlank(message = "Username must not be blank")
        @Email(message = "Username must be a valid email address")
        String username
) {
}
