package com.sb.video.streaming.services;

import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.dto.UserPage;
import com.sb.video.streaming.pagination.CursorPageRequest;
import com.sb.video.streaming.model.User;

import java.util.List;
import java.util.UUID;

public interface UserService {

    User getUserByName(String username);

    User getUserById(UUID id);

    List<User> getAllUsers();
    UserPage getUserPage(CursorPageRequest page);

    void deleteUser(UUID id);

    void deleteOwnAccount(UUID userId, String currentPassword);

    void deleteOwnVideo(UUID userId, UUID videoId);

    void changePassword(UUID userId, String currentPassword, String newPassword);

    void updateUsername(UUID userId, String newUsername);

    void registerUser(RegisterUserDTO user);

    boolean isUserExist(String username);
}
