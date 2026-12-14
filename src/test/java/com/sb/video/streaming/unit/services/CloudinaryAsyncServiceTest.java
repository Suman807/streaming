package com.sb.video.streaming.unit.services;

import com.sb.video.streaming.services.impl.CloudinaryAsyncServiceImpl;
import com.sb.video.streaming.services.CloudinaryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CloudinaryAsyncServiceTest {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final CloudinaryService cloudinaryService = mock(CloudinaryService.class);
    private final CloudinaryAsyncServiceImpl service = new CloudinaryAsyncServiceImpl(executor, cloudinaryService);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void ignoresNullAndEmptyLists() {
        service.deleteVideosAsync(null);
        service.deleteVideosAsync(List.of());
        verifyNoInteractions(cloudinaryService);
    }

    @Test
    void deletesEachIdEvenWhenOneCallFails() throws Exception {
        CountDownLatch calls = new CountDownLatch(3);
        when(cloudinaryService.deleteByPublicId("ok")).thenAnswer(invocation -> {
            calls.countDown();
            return Map.of("result", "ok");
        });
        when(cloudinaryService.deleteByPublicId("missing")).thenAnswer(invocation -> {
            calls.countDown();
            return Map.of("result", "not found");
        });
        when(cloudinaryService.deleteByPublicId("failed")).thenAnswer(invocation -> {
            calls.countDown();
            throw new IOException("network");
        });

        service.deleteVideosAsync(List.of("ok", "missing", "failed"));

        assertTrue(calls.await(5, TimeUnit.SECONDS));
        executor.close();
        verify(cloudinaryService).deleteByPublicId("ok");
        verify(cloudinaryService).deleteByPublicId("missing");
        verify(cloudinaryService).deleteByPublicId("failed");
    }
}
