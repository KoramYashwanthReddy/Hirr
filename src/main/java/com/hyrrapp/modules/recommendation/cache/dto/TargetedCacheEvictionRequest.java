package com.hyrrapp.modules.recommendation.cache.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for targeted, authorized recommendation cache evictions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TargetedCacheEvictionRequest {

    /** Recommendation category to evict (e.g. JOBS, CANDIDATES, or ALL) */
    private String category;

    /** Specific user scope */
    private Long userId;

    /** Specific company scope */
    private Long companyId;

    /** Specific entity key prefix (optional) */
    private String keyPrefix;

    /** Justification or correlation reference for audit logging */
    private String reason;
}
