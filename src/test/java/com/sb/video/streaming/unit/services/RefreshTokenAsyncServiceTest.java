package com.sb.video.streaming.unit.services;

import com.sb.video.streaming.config.AsyncConfig;
import com.sb.video.streaming.model.RefreshToken;
import com.sb.video.streaming.repository.RefreshTokenRepository;
import com.sb.video.streaming.services.impl.RefreshTokenAsyncServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefreshTokenAsyncServiceTest {
    private final ExecutorService workers = new AsyncConfig().cloudinaryVirtualExecutor();
    private final ExecutorService requests = Executors.newSingleThreadExecutor();
    private final RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
    private final RefreshTokenAsyncServiceImpl service = new RefreshTokenAsyncServiceImpl(workers, repository);

    @AfterEach
    void stopExecutors() throws InterruptedException {
        requests.shutdownNow();
        workers.shutdownNow();
        assertTrue(requests.awaitTermination(5, SECONDS), "Request executor did not stop");
        assertTrue(workers.awaitTermination(5, SECONDS), "Worker executor did not stop");
    }

    @Test
    void cleanupReturnsBeforeDeletionAndSharesFiveVirtualWorkerSlotsAcrossCalls() throws Exception {
        UUID firstUser = UUID.randomUUID();
        UUID secondUser = UUID.randomUUID();
        List<RefreshToken> firstBatch = revokedTokens(4);
        List<RefreshToken> secondBatch = revokedTokens(4);
        when(repository.findAllByUserId(firstUser)).thenReturn(firstBatch);
        when(repository.findAllByUserId(secondUser)).thenReturn(secondBatch);

        CountDownLatch fiveStarted = new CountDownLatch(5);
        CountDownLatch sixthInFlight = new CountDownLatch(1);
        CountDownLatch allowDeletes = new CountDownLatch(1);
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        Set<Thread> deletionThreads = ConcurrentHashMap.newKeySet();

        doAnswer(invocation -> {
            deletionThreads.add(Thread.currentThread());
            int running = inFlight.incrementAndGet();
            peak.accumulateAndGet(running, Math::max);
            if (running > 5) {
                sixthInFlight.countDown();
            }
            fiveStarted.countDown();
            try {
                allowDeletes.await();
                return null;
            } finally {
                inFlight.decrementAndGet();
            }
        }).when(repository).deleteById(any(UUID.class));

        try {
            requests.submit(() -> service.deleteExpiredAndRevokedTokensAsync(firstUser)).get(5, SECONDS);
            requests.submit(() -> service.deleteExpiredAndRevokedTokensAsync(secondUser)).get(5, SECONDS);
            assertTrue(fiveStarted.await(5, SECONDS), "Five deletions did not run concurrently");
            assertFalse(sixthInFlight.await(250, MILLISECONDS), "A sixth deletion ran while five were blocked");
        } finally {
            allowDeletes.countDown();
        }

        workers.shutdown();
        assertTrue(workers.awaitTermination(5, SECONDS), "Queued deletes did not finish");
        assertEquals(5, peak.get());
        assertEquals(8, deletionThreads.size());
        assertTrue(deletionThreads.stream().allMatch(Thread::isVirtual));
        Stream.concat(firstBatch.stream(), secondBatch.stream())
                .forEach(token -> verify(repository).deleteById(token.getId()));
    }

    @Test
    void releasesAllFivePermitsWhenDeletesThrowAndFinishesTheRemainingTasks() throws Exception {
        UUID user = UUID.randomUUID();
        List<RefreshToken> batch = revokedTokens(8);
        when(repository.findAllByUserId(user)).thenReturn(batch);
        AtomicInteger attempts = new AtomicInteger();
        doAnswer(invocation -> {
            if (attempts.incrementAndGet() <= 5) {
                throw new IllegalStateException("Simulated deletion failure");
            }
            return null;
        }).when(repository).deleteById(any(UUID.class));

        requests.submit(() -> service.deleteExpiredAndRevokedTokensAsync(user)).get(5, SECONDS);
        workers.shutdown();
        assertTrue(workers.awaitTermination(5, SECONDS), "A failed delete left a semaphore permit acquired");
        assertEquals(8, attempts.get());
        batch.forEach(token -> verify(repository).deleteById(token.getId()));
    }

    private List<RefreshToken> revokedTokens(int count) {
        Instant expiry = Instant.now().plusSeconds(600);
        return IntStream.range(0, count)
                .mapToObj(index -> RefreshToken.builder()
                        .id(UUID.randomUUID())
                        .expiresAt(expiry)
                        .revoked(true)
                        .build())
                .toList();
    }
}
