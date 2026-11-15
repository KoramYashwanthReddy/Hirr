package com.hyrrapp.common.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConcurrencyLockDto {
    private String resourceId;
    private String resourceType;
    private Long versionNumber;
    private Integer availableQuota;
    private Integer consumedQuota;
    private String lastIdempotencyKey;
    private String lastLockedBy;
    private String updatedAt;
}

