package com.hyrrapp.modules.cache.distributed.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheInvalidationRequest {

    @NotBlank(message = "namespace is required")
    private String namespace;

    @NotBlank(message = "cacheKeyPattern is required")
    private String cacheKeyPattern;

    private String tenantId;
    private String resourceType;
    private String resourceId;
    private Long resourceVersion;

    @NotBlank(message = "reason is required")
    private String reason;

    private String triggeredBy;
    private String correlationId;
}

