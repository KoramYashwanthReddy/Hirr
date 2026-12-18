package com.hyrrapp.identity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.identity.dto.AuthResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IdentityOAuthHandoffStoreTest {
    @Test
    void oneTimeHandoffKeepsTokensOutOfHandleAndNeverSerializesRefreshToken() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        var valueOps = mock(org.springframework.data.redis.core.ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class))).thenReturn(true);
        when(redis.execute(any(), anyList())).thenReturn("{\"intent\":\"LOGIN\",\"authentication\":{\"accessToken\":\"short-lived-access\"},\"linked\":false}");
        IdentityOAuthHandoffStore store = new IdentityOAuthHandoffStore(redis, new ObjectMapper());
        ReflectionTestUtils.setField(store, "enabled", true);

        String handle = store.create(new IdentityOAuthHandoffStore.HandoffResult("LOGIN",
                AuthResponse.of("short-lived-access", "must-not-be-stored", 900L, null), false));
        var saved = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(valueOps).setIfAbsent(eq("hirr:auth:oauth_handoff:" + handle), saved.capture(), any(java.time.Duration.class));
        assertEquals(43, handle.length());
        assertTrue(handle.matches("[A-Za-z0-9_-]{43}"));
        assertTrue(saved.getValue().contains("short-lived-access"));
        assertFalse(saved.getValue().contains("must-not-be-stored"));

        var result = store.consume(handle);
        assertEquals("LOGIN", result.intent());
        assertEquals("short-lived-access", result.authentication().getAccessToken());
        verify(redis).execute(any(), eq(List.of("hirr:auth:oauth_handoff:" + handle)));
    }

    @Test
    void concurrentHandoffReadsCanSucceedOnlyOnce() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        AtomicBoolean taken = new AtomicBoolean();
        when(redis.execute(any(), anyList())).thenAnswer(call -> taken.compareAndSet(false, true)
                ? "{\"intent\":\"LINK\",\"authentication\":null,\"linked\":true}" : null);
        IdentityOAuthHandoffStore store = new IdentityOAuthHandoffStore(redis, new ObjectMapper());
        ReflectionTestUtils.setField(store, "enabled", true);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        try {
            var attempts = java.util.stream.IntStream.range(0, 40).mapToObj(i -> executor.submit(() -> {
                try { store.consume("A".repeat(43)); return true; } catch (RuntimeException rejected) { return false; }
            })).toList();
            int completed = 0;
            for (Future<Boolean> attempt : attempts) if (attempt.get(5, TimeUnit.SECONDS)) completed++;
            assertEquals(1, completed);
        } finally {
            executor.shutdownNow();
        }
    }
}
