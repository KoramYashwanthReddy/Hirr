package com.hyrrapp.identity.service;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IdentityOAuthStateIntentTest {
    @SuppressWarnings("unchecked")
    @Test
    void oneTimeStateBindsLinkIntentAndAccountIdWithoutStoringBrowserBinding() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(redis.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenReturn("pkce-verifier:nonce-value:LINK:77");
        IdentityOAuthStateStore store = new IdentityOAuthStateStore(redis);
        ReflectionTestUtils.setField(store, "enabled", true);

        var created = store.createTransaction("apple", "pkce-verifier", "raw-browser-binding", "LINK", 77L);
        var stored = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(values).setIfAbsent(eq("hirr:auth:oauth_state:" + created.state()), stored.capture(), eq(Duration.ofMinutes(5)));
        assertTrue(stored.getValue().endsWith(":LINK:77"));
        assertFalse(stored.getValue().contains("raw-browser-binding"));

        var consumed = store.consumeTransaction(created.state(), "apple", "raw-browser-binding");
        assertEquals("LINK", consumed.intent());
        assertEquals(77L, consumed.userId());
        assertEquals("pkce-verifier", consumed.verifier());
        assertEquals("nonce-value", consumed.nonce());
        verify(redis).execute(any(RedisScript.class), eq(List.of("hirr:auth:oauth_state:" + created.state())),
                eq("APPLE"), anyString());
    }

    @Test
    void linkIntentCannotBeCreatedWithoutAnAuthenticatedUserId() {
        IdentityOAuthStateStore store = new IdentityOAuthStateStore(mock(StringRedisTemplate.class));
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> store.createTransaction("apple", "verifier", "binding", "LINK", null));
    }
}
