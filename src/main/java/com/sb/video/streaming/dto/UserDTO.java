package com.sb.video.streaming.dto;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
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

    @Builder.Default
    private Role role = Role.USER;

    public static UserDTO from(User user) {
        return new UserDTO(user.getId(), user.getUsername(), user.getRole());
    }
}
