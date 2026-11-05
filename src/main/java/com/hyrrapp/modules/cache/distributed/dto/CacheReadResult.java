package com.hyrrapp.modules.cache.distributed.dto;

import lombok.*;

import java.util.Optional;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheReadResult<T> {
    private T value;
    private boolean hit;
    private boolean miss;
    private boolean fallback;
    private boolean staleSuppressed;
    private Long generation;
    private String key;

    public Optional<T> getOptionalValue() {
        return Optional.ofNullable(value);
    }
}

