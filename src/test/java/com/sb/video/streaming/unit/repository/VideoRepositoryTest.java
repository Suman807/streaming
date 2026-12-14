package com.sb.video.streaming.unit.repository;

import com.sb.video.streaming.model.CloudinaryAsset;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.repository.UserRepository;
import com.sb.video.streaming.repository.VideoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ActiveProfiles("test")
class VideoRepositoryTest {

    @Autowired
    private VideoRepository videoRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldFindVideoByTitleAndReturnEmptyForMissingTitle() {
        User owner = saveUser("video-owner@example.com");
        Video saved = saveVideo(owner, "Existing title", "public-1");
        entityManager.clear();

        assertEquals(saved.getId(), videoRepository.findByTitle("Existing title").orElseThrow().getId());
        assertTrue(videoRepository.findByTitle("Missing title").isEmpty());
    }

    @Test
    void shouldFindOnlyVideosOwnedByUser() {
        User owner = saveUser("owner@example.com");
        User other = saveUser("other@example.com");
        Video first = saveVideo(owner, "First", "public-1");
        Video second = saveVideo(owner, "Second", "public-2");
        saveVideo(other, "Other", "public-3");
        entityManager.clear();

        List<UUID> foundIds = videoRepository.findByUserId(owner.getId()).stream().map(Video::getId).toList();

        assertEquals(2, foundIds.size());
        assertTrue(foundIds.containsAll(List.of(first.getId(), second.getId())));
        assertTrue(videoRepository.findByUserId(UUID.randomUUID()).isEmpty());
    }

    @Test
    void shouldReturnOnlyNonNullPublicIdsForUser() {
        User owner = saveUser("owner@example.com");
        User other = saveUser("other@example.com");
        saveVideo(owner, "With public ID", "public-1");
        saveVideo(owner, "No public ID", null);
        saveVideo(other, "Other user's video", "public-other");
        entityManager.clear();

        assertEquals(List.of("public-1"), videoRepository.findPublicIdsByUserId(owner.getId()));
        assertTrue(videoRepository.findPublicIdsByUserId(UUID.randomUUID()).isEmpty());
    }

    @Test
    void shouldDeleteOnlyVideosOwnedByUser() {
        User owner = saveUser("owner@example.com");
        User other = saveUser("other@example.com");
        Video first = saveVideo(owner, "First", "public-1");
        Video second = saveVideo(owner, "Second", "public-2");
        Video retained = saveVideo(other, "Retained", "public-3");
        entityManager.clear();

        videoRepository.deleteByUserId(owner.getId());
        videoRepository.flush();
        entityManager.clear();

        assertTrue(videoRepository.findById(first.getId()).isEmpty());
        assertTrue(videoRepository.findById(second.getId()).isEmpty());
        assertTrue(videoRepository.findByUserId(owner.getId()).isEmpty());
        assertEquals(retained.getId(), videoRepository.findById(retained.getId()).orElseThrow().getId());
    }

    @Test
    void shouldAllowDeletingVideosForUserWithNoVideos() {
        User owner = saveUser("owner@example.com");
        User other = saveUser("other@example.com");
        Video retained = saveVideo(other, "Retained", "public-1");
        entityManager.clear();

        videoRepository.deleteByUserId(owner.getId());
        videoRepository.flush();
        entityManager.clear();

        assertTrue(videoRepository.findByUserId(owner.getId()).isEmpty());
        assertTrue(videoRepository.findById(retained.getId()).isPresent());
    }

    private User saveUser(String username) {
        return userRepository.saveAndFlush(User.builder().username(username).build());
    }

    private Video saveVideo(User owner, String title, String publicId) {
        CloudinaryAsset asset = publicId == null ? null : CloudinaryAsset.builder().publicId(publicId).build();
        return videoRepository.saveAndFlush(Video.builder().user(owner).title(title).cloudinary(asset).build());
    }
}
