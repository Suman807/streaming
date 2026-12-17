package com.sb.video.streaming.unit.controller;

import com.sb.video.streaming.dto.UserPage;
import com.sb.video.streaming.dto.VideoPage;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.pagination.CursorPageRequest;
import com.sb.video.streaming.pagination.CursorPageRequest.Scope;
import com.sb.video.streaming.services.UserService;
import com.sb.video.streaming.services.VideoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=test-only-secret-key-change-me-0123456789abcdef",
        "cloudinary.cloud_name=test", "cloudinary.api_key=test", "cloudinary.api_secret=test"
})
class AdminControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean VideoService videoService;
    @MockitoBean UserService userService;

    @Test
    void listsVideosAndUsers() throws Exception {
        when(videoService.getAllVideos()).thenReturn(List.of());
        when(userService.getAllUsers()).thenReturn(List.of());

        mvc.perform(get("/admin").with(admin())).andExpect(status().isOk());
        mvc.perform(get("/admin/users").with(admin())).andExpect(status().isOk());

        verify(videoService).getAllVideos();
        verify(userService).getAllUsers();
    }

    @Test
    void getsAndDeletesResourcesForSuppliedUserId() throws Exception {
        UUID userId = UUID.randomUUID();
        when(videoService.getAllVideosbyUserId(userId)).thenReturn(List.of());

        mvc.perform(get("/admin/users/videos").with(admin())
                .contentType(MediaType.TEXT_PLAIN).content(userId.toString())).andExpect(status().isOk());
        mvc.perform(delete("/admin/delete/videos").with(admin())
                .contentType(MediaType.TEXT_PLAIN).content(userId.toString())).andExpect(status().isOk());
        mvc.perform(delete("/admin/delete/user").with(admin())
                .contentType(MediaType.TEXT_PLAIN).content(userId.toString())).andExpect(status().isOk());

        verify(videoService).getAllVideosbyUserId(userId);
        verify(videoService).deleteByUser(userId);
        verify(userService).deleteUser(userId);
    }

    @Test
    void paginatedListsUseTheSignedInAdminAndRequestedUserScopes() throws Exception {
        User admin = User.builder().id(UUID.randomUUID()).username("admin@example.com")
                .password("unused").role(Role.ADMIN).build();
        var signedInAdmin = authentication(new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities()));
        UUID targetUserId = UUID.randomUUID();
        var allVideos = new CursorPageRequest(2, Scope.ADMIN_VIDEOS, admin.getId(), null, null);
        var allUsers = new CursorPageRequest(2, Scope.ADMIN_USERS, admin.getId(), null, null);
        var userVideos = new CursorPageRequest(2, Scope.ADMIN_USER_VIDEOS, admin.getId(), targetUserId, null);
        when(videoService.getVideoPage(allVideos)).thenReturn(new VideoPage(List.of(), "videos-next"));
        when(userService.getUserPage(allUsers)).thenReturn(new UserPage(List.of(), "users-next"));
        when(videoService.getVideoPage(userVideos)).thenReturn(new VideoPage(List.of(), "user-videos-next"));

        mvc.perform(get("/admin").with(signedInAdmin).param("pageSize", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nextPageToken").value("videos-next"));
        mvc.perform(get("/admin/users").with(signedInAdmin).param("pageSize", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nextPageToken").value("users-next"));
        mvc.perform(get("/admin/users/{userId}/videos", targetUserId).with(signedInAdmin).param("pageSize", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nextPageToken").value("user-videos-next"));
    }

    @Test
    void userAndVideoPathsUseTheIdsFromTheRoute() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID videoId = UUID.randomUUID();
        when(videoService.getAllVideosbyUserId(userId)).thenReturn(List.of());

        mvc.perform(get("/admin/users/{userId}/videos", userId).with(admin()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(delete("/admin/videos/{videoId}", videoId).with(admin()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/admin/users/{userId}/videos", userId).with(admin()))
                .andExpect(status().isOk()).andExpect(content().string("Successfully deleted videos"));
        mvc.perform(delete("/admin/users/{userId}", userId).with(admin()))
                .andExpect(status().isOk()).andExpect(content().string("Successfully deleted user"));

        verify(videoService).getAllVideosbyUserId(userId);
        verify(videoService).delete(videoId);
        verify(videoService).deleteByUser(userId);
        verify(userService).deleteUser(userId);
    }

    @Test
    void adminRoutesRequireAuthentication() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isUnauthorized());
    }

    @Test
    void regularUserCannotCallAdminEndpoint() throws Exception {
        User user = User.builder().id(UUID.randomUUID()).username("regular@example.com")
                .password("unused").role(Role.USER).build();
        mvc.perform(get("/admin").with(authentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void malformedUserIdIsRejected() throws Exception {
        mvc.perform(get("/admin/users/videos").with(admin())
                .contentType(MediaType.TEXT_PLAIN).content("not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        User user = User.builder().id(UUID.randomUUID()).username("admin@example.com")
                .password("unused").role(Role.ADMIN).build();
        return authentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
