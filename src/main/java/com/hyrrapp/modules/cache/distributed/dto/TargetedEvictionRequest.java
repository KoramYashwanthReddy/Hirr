package com.hyrrapp.modules.cache.distributed.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TargetedEvictionRequest {

    @NotBlank(message = "namespace is required")
    private String namespace;

    private String cacheKeyPattern;

    private String tenantId;

    @NotBlank(message = "justification reason is mandatory for targeted eviction")
    private String reason;

    private String actorEmail;

    private boolean dryRun;
}

