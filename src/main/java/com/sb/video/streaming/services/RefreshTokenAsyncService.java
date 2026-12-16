package com.sb.video.streaming.services;

import java.util.UUID;

public interface RefreshTokenAsyncService {
    void deleteExpiredAndRevokedTokensAsync(UUID userId);
}
