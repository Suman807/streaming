package com.sb.video.streaming.services.impl;

import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.services.RefreshTokenAsyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenAsyncServiceImpl implements RefreshTokenAsyncService {

    private final int MAX_AVAILABLE = 5;
    private final ExecutorService RefreshTokenVirtualExecutor;
    private final RefreshTokenRepository refreshTokenRepository;

    // Limits concurrent Refresh token DB calls to 5 at a time
    private final Semaphore concurrencyLimit = new Semaphore(MAX_AVAILABLE);

    @Override
    public void deleteExpiredAndRevokedTokensAsync(UUID userId) {
        List<RefreshToken> refreshTokens = refreshTokenRepository.findAllByUserId(userId)
                .stream()
                .filter(refreshToken -> refreshToken.isRevoked() || refreshToken.getExpiresAt().isBefore(Instant.now()))
                .toList();

        if (refreshTokens.isEmpty()) {
            log.warn("No refresh tokens found for userId {}", userId);
            return;
        }

        List<CompletableFuture<Void>> futures = refreshTokens.stream()
                .map(refreshToken -> CompletableFuture.runAsync(() -> {
                    try {
                        concurrencyLimit.acquire();
                        try {
                            refreshTokenRepository.deleteById(refreshToken.getId());
                        }
                        finally {
                            concurrencyLimit.release();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new CompletionException(e);
                    }

                }, RefreshTokenVirtualExecutor)
                                .exceptionally( ex -> {
                                    log.error("Unable to delete revoked and expired refresh token={}",refreshToken, ex);
                                    return null;
                                })).toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenRun(() -> log.info("Completed RefreshToken cleanup for {} tokens", refreshTokens.size()));

    }
}
