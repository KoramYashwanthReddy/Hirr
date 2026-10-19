package com.hyrrapp.modules.billing.cache;

import lombok.*;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheEntryWrapper<T> implements Serializable {
    private static final long serialVersionUID = 1L;

    private T payload;
    private long generationToken;
    private long version;
    private long createdAtEpochMs;
    private String etag;

    public boolean isValidForGeneration(long currentGeneration) {
        return this.generationToken == currentGeneration;
    }
}
