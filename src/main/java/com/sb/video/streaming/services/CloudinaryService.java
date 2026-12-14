package com.sb.video.streaming.services;

import java.io.IOException;
import java.util.Map;

import com.sb.video.streaming.model.response.CloudinaryResponse;
import com.sb.video.streaming.payload.CustomMessage;
import org.springframework.web.multipart.MultipartFile;

public interface CloudinaryService {
    CloudinaryResponse uploadVideo(MultipartFile file) throws IOException;
    Map deleteByPublicId(String publicId) throws IOException;
}
