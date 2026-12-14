package com.sb.video.streaming.dto;

import com.sb.video.streaming.model.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserDTO {
    private UUID id;
    private String username;
    private String password;

    @Builder.Default
    private Role role = Role.USER;
}
