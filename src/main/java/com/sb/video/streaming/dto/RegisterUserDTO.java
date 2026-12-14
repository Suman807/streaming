package com.sb.video.streaming.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterUserDTO {
    @NotBlank(message = "Username must not be blank")
    @Email(message = "Username must be a valid email address")
    private String username;

    @NotBlank(message = "Password must not be blank")
    @Size(min = 9, message = "Password must be at least 9 characters long")
    @Pattern(regexp = "(?s).*[\\p{P}\\p{S}].*", message = "Password must contain at least one special character")
    private String password;
}
