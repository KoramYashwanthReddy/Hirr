package com.hyrrapp.modules.cache.distributed.dto;

import com.hyrrapp.modules.cache.distributed.enums.InvalidationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheInvalidationEventDto {
    private Long id;
    private String invalidationId;
    private String namespace;
    private String cacheKeyPattern;
    private String tenantId;
    private String resourceType;
    private String resourceId;
    private Long resourceVersion;
    private String reason;
    private InvalidationStatus status;
    private int retryCount;
    private String errorMessage;
    private String triggeredBy;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}

