package com.hyrrapp.modules.recommendation.cache.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Result DTO for targeted cache eviction operations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TargetedCacheEvictionResult {

    private String status;
    private String category;
    private Long userId;
    private Long companyId;
    private List<String> evictedPatterns;
    private long executionTimeMs;
    private LocalDateTime timestamp;
    private String message;
}
