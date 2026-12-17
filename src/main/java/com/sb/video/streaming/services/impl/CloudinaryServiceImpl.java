package com.sb.video.streaming.services.impl;

import java.io.IOException;
import java.util.Map;

import com.cloudinary.utils.ObjectUtils;
import com.sb.video.streaming.model.response.CloudinaryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.cloudinary.Cloudinary;
import com.sb.video.streaming.services.CloudinaryService;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;

@Slf4j
@Service
@RequiredArgsConstructor
public class CloudinaryServiceImpl implements CloudinaryService {

    @Value("${folder}")
    private String folder;
    private final Cloudinary cloudinary;

    @CircuitBreaker(name = "cloudinaryCB")
    @Bulkhead(name = "cloudinaryBulkhead")
    @RateLimiter(name = "cloudinaryRateLimiter")
    @Override
    public CloudinaryResponse uploadVideo(MultipartFile file) throws IOException {
        try {
            Map<?,?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    com.cloudinary.utils.ObjectUtils.asMap(
                            "resource_type", "video",
                            "folder", folder
                    ));

            return CloudinaryResponse.builder()
                    .secureUrl(uploadResult.get("secure_url").toString())
                    .publicId(uploadResult.get("public_id").toString())
                    .assetId(uploadResult.get("asset_id").toString())
                    .build();
        }
        catch (IOException ex) {
            throw new IOException("Cloudinary video upload failed");
        }
    }

    @Override
    public Map<?,?> deleteByPublicId(String publicId) throws IOException {
        try {
            return (Map<?,?>) cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.asMap(
                            "resource_type", "video",
                            "invalidate", true
                    )
            );
        }
        catch (IOException ex) {
            throw new IOException("Cloudinary video deletion failed");
        }

    }
}
