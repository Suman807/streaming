package com.sb.video.streaming.services.impl;

import com.sb.video.streaming.dto.VideoPage;
import com.sb.video.streaming.dto.VideoResponseDTO;
import com.sb.video.streaming.model.CloudinaryAsset;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import com.sb.video.streaming.model.response.CloudinaryResponse;
import com.sb.video.streaming.pagination.CursorPageRequest;
import com.sb.video.streaming.repository.VideoRepository;
import com.sb.video.streaming.services.CloudinaryAsyncService;
import com.sb.video.streaming.services.CloudinaryService;
import com.sb.video.streaming.services.VideoService;

import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import com.sb.video.streaming.exception.VideoUploadException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VideoServiceImpl implements VideoService {

    private final VideoRepository videoRepository;
    private final CloudinaryService cloudinaryService;
    private final CloudinaryAsyncService cloudinaryAsyncService;

    @Override
    public Video save(Video video, MultipartFile file) {
        video.setContentType(file.getContentType());
        try {
            CloudinaryResponse cloudinaryResponse = cloudinaryService.uploadVideo(file);
            if (!StringUtils.hasText(cloudinaryResponse.secureUrl())
                    || !StringUtils.hasText(cloudinaryResponse.publicId())
                    || !StringUtils.hasText(cloudinaryResponse.assetId())){
                throw new IllegalStateException("Cloudinary returned bad response");
            }
            video.setCloudinary(
                    CloudinaryAsset.builder()
                            .publicId(cloudinaryResponse.publicId())
                            .assetId(cloudinaryResponse.assetId())
                            .secureUrl(cloudinaryResponse.secureUrl())
                            .build()
            );

        } catch (RequestNotPermitted ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Cloudinary video upload failed", ex);
            throw new VideoUploadException(ex);
        }

        return videoRepository.save(video);
    }

    @Override
    public Video get(UUID videoId) {
        return videoRepository.findById(videoId).orElse(null);
    }

    @Override
    public List<Video> getByUser(User user) {
        return videoRepository.findByUserId(user.getId());
    }

    @Override
    public List<Video> getAllVideosbyUserId(UUID uuid) {
        return videoRepository.findByUserId(uuid);
    }

    @Override
    public Video getByTitle(String title) {
        return videoRepository.findByTitle(title).orElse(null);
    }

    @Override
    public List<Video> getAllVideos() {
        return videoRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public VideoPage getVideoPage(CursorPageRequest page) {
        CursorPageRequest.Position after = page.after();
        List<Video> rows = videoRepository.findVideoPage(page.targetUserId(),
                after == null ? null : after.date(), after == null ? null : after.id(),
                PageRequest.ofSize(page.size() + 1));
        return page.toPage(rows, VideoResponseDTO::from,
                video -> new CursorPageRequest.Position(video.getUploadDate(), video.getId()), VideoPage::new);
    }

    @Override
    @Transactional
    public void delete(UUID videoId) {
        deleteVideo(videoRepository.findById(videoId)
                .orElseThrow(() -> new NoSuchElementException("Video not found")));
    }

    @Override
    @Transactional
    public void deleteOwnedVideo(UUID userId, UUID videoId) {
        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new NoSuchElementException("Video not found"));
        if (!video.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Video does not belong to this user");
        }

        deleteVideo(video);
    }

    private void deleteVideo(Video video) {
        String publicId = video.getCloudinary() == null ? null : video.getCloudinary().getPublicId();
        videoRepository.delete(video);
        if (StringUtils.hasText(publicId)) {
            scheduleCloudinaryDeletion(List.of(publicId));
        }
    }

    @Override
    @Transactional
    public void deleteByUser(UUID userId) {
        //1. Fetch public IDs from the embedded Cloudinary columns before deletion
        List<String> publicIds = videoRepository.findPublicIdsByUserId(userId);

        // 2. Delete video rows first (avoids FK constraint errors)
        //Bulk delete all video rows for this user
        videoRepository.deleteByUserId(userId);

        if (!publicIds.isEmpty()) {
            scheduleCloudinaryDeletion(publicIds);
        }

    }

    private void scheduleCloudinaryDeletion(List<String> publicIds) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cloudinaryAsyncService.deleteVideosAsync(publicIds);
            }
        });
    }

}
