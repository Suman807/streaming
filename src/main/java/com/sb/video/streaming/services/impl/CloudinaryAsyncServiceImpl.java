package com.sb.video.streaming.services.impl;

import com.sb.video.streaming.services.CloudinaryAsyncService;
import com.sb.video.streaming.services.CloudinaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CloudinaryAsyncServiceImpl implements CloudinaryAsyncService {

    private final int MAX_AVAILABLE = 5;
    private final ExecutorService cloudinaryVirtualExecutor;
    private final CloudinaryService cloudinaryService;

    // Limits concurrent Cloudinary HTTP calls to 5 at a time
    private final Semaphore concurrencyLimit = new Semaphore(MAX_AVAILABLE);

    @Override
    public void deleteVideosAsync(List<String> publicIds) {
        if (publicIds==null || publicIds.isEmpty()) {
            log.error("Public Ids cannot be empty");
            return;
        }

        List<CompletableFuture<Void>> futures = publicIds.stream()
                .map(publicId -> CompletableFuture.runAsync(() -> {
                    try {
                        concurrencyLimit.acquire();
                        try {
                            Map<?,?> response = cloudinaryService.deleteByPublicId(publicId);
                            Object result = response.get("result");
                            if (!"ok".equals(result) && !"not found".equals(result)) {
                                log.warn("Unexpected Cloudinary delete result for {}: {}", publicId, result);
                            }
                        }
                        finally {
                            concurrencyLimit.release();
                        }
                    }catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new CompletionException(e);
                    }catch (IOException e){
                        throw new CompletionException(e);
                    }
                }, cloudinaryVirtualExecutor)
                        .exceptionally( ex -> {
                                log.error("Failed to delete Cloudinary video with publicId={}", publicId, ex);
                                return null;
                            }
                            )).toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenRun(() -> log.info("Completed Cloudinary cleanup for {} videos", publicIds.size()));


    }



}
