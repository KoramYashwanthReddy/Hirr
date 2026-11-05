package com.hyrrapp.search.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SearchCacheEnvelopeTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Should correctly serialize and deserialize SearchCacheEnvelope with generic payload")
    void testSerializationRoundTrip() throws Exception {
        long now = System.currentTimeMillis();
        Map<String, String> payload = Map.of("key1", "value1", "status", "SUCCESS");

        SearchCacheEnvelope<Map<String, String>> envelope = SearchCacheEnvelope.<Map<String, String>>builder()
                .schemaVersion(1)
                .cacheKey("hyrrapp:search:test:key")
                .authTier("USER")
                .tenantId(10L)
                .cachedAtEpochMs(now)
                .ttlSeconds(300L)
                .payload(payload)
                .build();

        String json = objectMapper.writeValueAsString(envelope);
        assertThat(json).contains("\"schemaVersion\":1");
        assertThat(json).contains("\"authTier\":\"USER\"");
        assertThat(json).contains("\"tenantId\":10");

        SearchCacheEnvelope<Map<String, String>> deserialized = objectMapper.readValue(
                json, new TypeReference<SearchCacheEnvelope<Map<String, String>>>() {}
        );

        assertThat(deserialized.getSchemaVersion()).isEqualTo(1);
        assertThat(deserialized.getCacheKey()).isEqualTo("hyrrapp:search:test:key");
        assertThat(deserialized.getAuthTier()).isEqualTo("USER");
        assertThat(deserialized.getTenantId()).isEqualTo(10L);
        assertThat(deserialized.getTtlSeconds()).isEqualTo(300L);
        assertThat(deserialized.getPayload()).containsEntry("key1", "value1").containsEntry("status", "SUCCESS");
        assertThat(deserialized.isExpired()).isFalse();
    }

    @Test
    @DisplayName("Should report isExpired=true when expired")
    void testExpiredEnvelope() {
        long past = System.currentTimeMillis() - 500_000L;
        SearchCacheEnvelope<String> envelope = SearchCacheEnvelope.<String>builder()
                .schemaVersion(1)
                .cacheKey("test")
                .cachedAtEpochMs(past)
                .ttlSeconds(60L) // 60s TTL, created 500s ago
                .payload("old")
                .build();

        assertThat(envelope.isExpired()).isTrue();
    }
}

