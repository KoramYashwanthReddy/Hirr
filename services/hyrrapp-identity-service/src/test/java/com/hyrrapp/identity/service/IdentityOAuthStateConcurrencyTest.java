package com.hyrrapp.identity.service;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IdentityOAuthStateConcurrencyTest {
    @Test
    void concurrentCallbackReplaysCanConsumeOneStateOnlyOnce() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        AtomicBoolean consumed = new AtomicBoolean();
        when(redis.execute(any(), anyList(), any(), any())).thenAnswer(invocation ->
                consumed.compareAndSet(false, true) ? "verifier:nonce:LOGIN:-" : null);
        IdentityOAuthStateStore store = new IdentityOAuthStateStore(redis);
        ReflectionTestUtils.setField(store, "enabled", true);
        ExecutorService pool = Executors.newFixedThreadPool(12);
        try {
            List<Future<Boolean>> attempts = java.util.stream.IntStream.range(0, 48)
                    .mapToObj(i -> pool.submit(() -> {
                        try { store.consumeTransaction("state", "google", "browser-binding"); return true; }
                        catch (RuntimeException rejected) { return false; }
                    })).toList();
            long successful = 0;
            for (Future<Boolean> attempt : attempts) if (attempt.get(5, TimeUnit.SECONDS)) successful++;
            assertEquals(1, successful);
            verify(redis, times(48)).execute(any(), eq(List.of("hirr:auth:oauth_state:state")), eq("GOOGLE"), any());
        } finally {
            pool.shutdownNow();
        }
    }
}
