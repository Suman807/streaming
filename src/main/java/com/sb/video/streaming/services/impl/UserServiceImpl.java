package com.sb.video.streaming.services.impl;

import com.sb.video.streaming.dto.RegisterUserDTO;
import com.sb.video.streaming.dto.UserDTO;
import com.sb.video.streaming.dto.UserPage;
import com.sb.video.streaming.exception.ResourceAlreadyExistsException;
import com.sb.video.streaming.pagination.CursorPageRequest;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.VideoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final VideoService videoService;
    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    public User getUserByName(String username){
        return userRepository.findByUsername(username).orElseThrow(()-> new IllegalArgumentException("user not found"));
    }

    @Override
    public User getUserById(UUID id){
        return userRepository.findById(id).orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    @Override
    public List<User> getAllUsers(){
        return userRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public UserPage getUserPage(CursorPageRequest page) {
        CursorPageRequest.Position after = page.after();
        List<User> rows = userRepository.findUserPage(page.callerId(), after == null ? null : after.id(),
                PageRequest.ofSize(page.size() + 1));
        return page.toPage(rows, UserDTO::from,
                user -> new CursorPageRequest.Position(null, user.getId()), UserPage::new);
    }

    @Override
    @Transactional
    public void deleteUser(UUID id){
        getUserById(id);
        videoService.deleteByUser(id);
        refreshTokenRepository.deleteAllByUserId(id);
        userRepository.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteOwnAccount(UUID userId, String currentPassword) {
        User user = getUserById(userId);
        verifyCurrentPassword(user, currentPassword);
        deleteUser(userId);
    }

    @Override
    public void deleteOwnVideo(UUID userId, UUID videoId) {
        videoService.deleteOwnedVideo(userId, videoId);
    }

    @Override
    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = getUserById(userId);
        verifyCurrentPassword(user, currentPassword);
        user.setPassword(bCryptPasswordEncoder.encode(newPassword));
        userRepository.saveAndFlush(user);
        refreshTokenRepository.deleteAllByUserId(userId);
    }

    @Override
    @Transactional
    public void updateUsername(UUID userId, String newUsername) {
        User user = getUserById(userId);
        if (user.getUsername().equals(newUsername)) {
            return;
        }
        if (isUserExist(newUsername)) {
            throw new ResourceAlreadyExistsException("user already exists " + newUsername);
        }
        user.setUsername(newUsername);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceAlreadyExistsException("user already exists " + newUsername);
        }
        refreshTokenRepository.deleteAllByUserId(userId);
    }

    private void verifyCurrentPassword(User user, String currentPassword) {
        if (!bCryptPasswordEncoder.matches(currentPassword, user.getPassword())) {
            throw new AccessDeniedException("Current password is incorrect");
        }
    }

    @Override
    public void registerUser(RegisterUserDTO user){
        if (isUserExist(user.getUsername())){
            throw new ResourceAlreadyExistsException("user already exists " + user.getUsername());
        }
        User newUser = User.builder()
                .username(user.getUsername())
                .password(bCryptPasswordEncoder.encode(user.getPassword()))
                .build();

        userRepository.save(newUser);
    }

    @Override
    public boolean isUserExist(String username){
        return userRepository.findByUsername(username).isPresent();
    }
}
