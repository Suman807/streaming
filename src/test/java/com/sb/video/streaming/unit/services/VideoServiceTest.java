package com.sb.video.streaming.unit.services;

import com.sb.video.streaming.model.CloudinaryAsset;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.model.response.CloudinaryResponse;
import com.sb.video.streaming.exception.VideoUploadException;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.repository.VideoRepository;
import com.sb.video.streaming.services.impl.VideoServiceImpl;
import com.sb.video.streaming.services.VideoService;
import com.sb.video.streaming.services.CloudinaryService;
import com.sb.video.streaming.services.CloudinaryAsyncService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@ActiveProfiles("test")
@Import(VideoServiceImpl.class)
class VideoServiceTest {

    @Autowired
    private VideoService videoService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VideoRepository videoRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private CloudinaryService cloudinaryService;

    @MockitoBean
    private CloudinaryAsyncService cloudinaryAsyncService;

    @Test
    void savePersistsCloudinaryMetadataAndContentType() throws Exception {
        User user = saveUser("upload");
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1});
        when(cloudinaryService.uploadVideo(file)).thenReturn(new CloudinaryResponse(
                "https://example.com/clip.mp4", "videos/clip", "asset-1", "ok"));

        Video saved = videoService.save(Video.builder().title("clip").user(user).build(), file);

        assertEquals("video/mp4", saved.getContentType());
        assertEquals("videos/clip", saved.getCloudinary().getPublicId());
        assertTrue(videoRepository.existsById(saved.getId()));
    }

    @Test
    void saveRejectsIncompleteCloudinaryResponseWithoutPersisting() throws Exception {
        User user = saveUser("bad-upload");
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1});
        long before = videoRepository.count();
        when(cloudinaryService.uploadVideo(file)).thenReturn(new CloudinaryResponse("", "id", "asset", "ok"));

        assertThrows(VideoUploadException.class,
                () -> videoService.save(Video.builder().title("clip").user(user).build(), file));
        assertEquals(before, videoRepository.count());
    }

    @Test
    void lookupMethodsReturnStoredDataOrEmptyResults() {
        User user = saveUser("lookup");
        Video video = saveVideo(user, "unique-title", "public-id");

        assertEquals(video.getId(), videoService.get(video.getId()).getId());
        assertNull(videoService.get(UUID.randomUUID()));
        assertEquals(video.getId(), videoService.getByTitle("unique-title").getId());
        assertNull(videoService.getByTitle("missing"));
        assertEquals(List.of(video.getId()), videoService.getAllVideosbyUserId(user.getId())
                .stream().map(Video::getId).toList());
        assertTrue(videoService.getAllVideos().stream().anyMatch(v -> v.getId().equals(video.getId())));
    }

    @Test
    void deleteByIdRemovesExistingVideo() {
        User user = saveUser("delete-by-id");
        Video video = saveVideo(user, "delete-me", null);
        videoService.delete(video.getId());
        videoRepository.flush();
        assertFalse(videoRepository.existsById(video.getId()));
    }

    @Test
    void getByUserReturnsOnlyThatUsersVideos() {
        User firstUser = userRepository.saveAndFlush(User.builder()
                .username("first-user@example.com")
                .password("unused")
                .role(Role.USER)
                .build());
        User secondUser = userRepository.saveAndFlush(User.builder()
                .username("second-user@example.com")
                .password("unused")
                .role(Role.USER)
                .build());

        Video firstVideo = videoRepository.saveAndFlush(Video.builder().title("first").user(firstUser).build());
        Video secondVideo = videoRepository.saveAndFlush(Video.builder().title("second").user(firstUser).build());
        videoRepository.saveAndFlush(Video.builder().title("other user's video").user(secondUser).build());

        List<Video> result = videoService.getByUser(firstUser);

        assertEquals(2, result.size());
        assertTrue(result.stream().map(Video::getId).toList()
                .containsAll(List.of(firstVideo.getId(), secondVideo.getId())));
        assertEquals(List.of(), videoService.getByUser(User.builder().id(java.util.UUID.randomUUID()).build()));
    }

    @Test
    void userIdIndexExistsAndIsChosenForLookup() {
        Integer indexCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.INDEXES " +
                        "WHERE LOWER(TABLE_NAME) = 'videos' AND LOWER(INDEX_NAME) = 'video_user_id_idx'",
                Integer.class);
        assertEquals(1, indexCount);

        String plan = jdbcTemplate.queryForObject(
                "EXPLAIN SELECT * FROM videos WHERE user_id = ?",
                String.class,
                java.util.UUID.randomUUID());
        assertTrue(plan.toLowerCase().contains("video_user_id_idx"), plan);
    }

    @Test
    void deleteByUserDeletesOnlyThatUsersVideosAndSchedulesCloudinaryDeletionAfterCommit() {
        User targetUser = saveUser("delete-target");
        User otherUser = saveUser("delete-other");
        Video first = saveVideo(targetUser, "first", "public-1");
        Video second = saveVideo(targetUser, "second", "public-2");
        Video withoutPublicId = saveVideo(targetUser, "without-public-id", null);
        Video otherVideo = saveVideo(otherUser, "other", "other-public-id");

        videoService.deleteByUser(targetUser.getId());

        assertFalse(videoRepository.existsById(first.getId()));
        assertFalse(videoRepository.existsById(second.getId()));
        assertFalse(videoRepository.existsById(withoutPublicId.getId()));
        assertTrue(videoRepository.existsById(otherVideo.getId()));
        verifyNoInteractions(cloudinaryAsyncService);

        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertFalse(videoRepository.existsById(first.getId()));
        assertFalse(videoRepository.existsById(second.getId()));
        assertFalse(videoRepository.existsById(withoutPublicId.getId()));
        assertTrue(videoRepository.existsById(otherVideo.getId()));
        verify(cloudinaryAsyncService).deleteVideosAsync(argThat(ids ->
                ids.size() == 2 && Set.copyOf(ids).equals(Set.of("public-1", "public-2"))));
    }

    @Test
    void deleteByUserWithNoPublicIdsDeletesRowsWithoutSchedulingCloudinaryDeletion() {
        User user = saveUser("no-public-ids");
        Video video = saveVideo(user, "without-public-id", null);

        videoService.deleteByUser(user.getId());

        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertFalse(videoRepository.existsById(video.getId()));
        verifyNoInteractions(cloudinaryAsyncService);
    }

    @Test
    void deleteByUserDoesNotScheduleCloudinaryDeletionWhenTransactionRollsBack() {
        User user = saveUser("rollback");
        saveVideo(user, "to-rollback", "rollback-public-id");

        videoService.deleteByUser(user.getId());
        verify(cloudinaryAsyncService, never()).deleteVideosAsync(anyList());

        TestTransaction.flagForRollback();
        TestTransaction.end();

        verifyNoInteractions(cloudinaryAsyncService);
    }

    private User saveUser(String prefix) {
        return userRepository.saveAndFlush(User.builder()
                .username(prefix + "-" + UUID.randomUUID() + "@example.com")
                .password("unused")
                .role(Role.USER)
                .build());
    }

    private Video saveVideo(User user, String title, String publicId) {
        CloudinaryAsset cloudinary = publicId == null ? null : CloudinaryAsset.builder()
                .publicId(publicId)
                .build();
        return videoRepository.saveAndFlush(Video.builder()
                .title(title)
                .user(user)
                .cloudinary(cloudinary)
                .build());
    }
}
