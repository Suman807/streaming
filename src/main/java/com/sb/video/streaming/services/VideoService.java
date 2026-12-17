package com.sb.video.streaming.services;

import com.sb.video.streaming.dto.VideoPage;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.pagination.CursorPageRequest;
import org.springframework.web.multipart.MultipartFile;

import com.sb.video.streaming.model.Video;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

public interface VideoService {

    //save video
    Video save(Video video, MultipartFile file);

    //get video
    Video get(UUID videoId);

    //get video by user
    List<Video> getByUser(User user);

    //get video by userId
    List<Video> getAllVideosbyUserId(UUID uuid);

    //get video by title
    Video getByTitle(String title);

    //get All video
    List<Video> getAllVideos();

    VideoPage getVideoPage(CursorPageRequest page);

    //delete the video by Id
    void delete(UUID videoId);

    void deleteOwnedVideo(UUID userId, UUID videoId);

    //delete the videos by user
    void deleteByUser(UUID userId);
}
