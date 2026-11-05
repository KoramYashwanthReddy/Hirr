package com.hyrrapp.search.cache;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Versioned, tamper-evident envelope for cached search payloads (Module 43).
 *
 * <p>Encapsulates payload data along with tenant ID and authorization tier
 * for post-deserialization validation, preventing cross-tenant or privilege-escalating
 * cache hits.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SearchCacheEnvelope<T> implements Serializable {

    @Builder.Default
    private int schemaVersion = 1;

    private String cacheKey;
    private String authTier;
    private Long tenantId;
    private long cachedAtEpochMs;
    private long ttlSeconds;

    private T payload;

    @JsonIgnore
    public boolean isExpired() {
        if (ttlSeconds <= 0) {
            return false;
        }
        return System.currentTimeMillis() > (cachedAtEpochMs + (ttlSeconds * 1000L));
    }
}
