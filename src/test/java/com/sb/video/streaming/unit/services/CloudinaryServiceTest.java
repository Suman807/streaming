package com.sb.video.streaming.unit.services;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.sb.video.streaming.model.response.CloudinaryResponse;
import com.sb.video.streaming.services.impl.CloudinaryServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CloudinaryServiceTest {
    @Mock Cloudinary cloudinary;
    @Mock Uploader uploader;
    @InjectMocks CloudinaryServiceImpl service;

    @Test
    void uploadsVideoWhenSynchronousResponseHasNoStatus() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1, 2});
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(eq(new byte[]{1, 2}), any(Map.class))).thenReturn(Map.of(
                "secure_url", "https://example.com/clip.mp4", "public_id", "videos/clip",
                "asset_id", "asset-1"));

        CloudinaryResponse result = service.uploadVideo(file);

        assertEquals("https://example.com/clip.mp4", result.secureUrl());
        assertEquals("videos/clip", result.publicId());
        assertEquals("asset-1", result.assetId());
        verify(uploader).upload(eq(new byte[]{1, 2}), any(Map.class));
    }

    @Test
    void uploadIoFailureIsReported() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1});
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any(Map.class))).thenThrow(new IOException("network"));

        IOException error = assertThrows(IOException.class, () -> service.uploadVideo(file));
        assertEquals("Cloudinary video upload failed", error.getMessage());
        verify(uploader).upload(any(), any(Map.class));
    }

    @Test
    void deletesVideoByPublicId() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.destroy(eq("videos/clip"), any(Map.class))).thenReturn(Map.of("result", "ok"));

        assertEquals("ok", service.deleteByPublicId("videos/clip").get("result"));
        verify(uploader).destroy(eq("videos/clip"), any(Map.class));
    }

    @Test
    void deletionIoFailureIsReported() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.destroy(any(String.class), any(Map.class))).thenThrow(new IOException("network"));

        IOException error = assertThrows(IOException.class, () -> service.deleteByPublicId("videos/clip"));
        assertEquals("Cloudinary video deletion failed", error.getMessage());
    }
}
