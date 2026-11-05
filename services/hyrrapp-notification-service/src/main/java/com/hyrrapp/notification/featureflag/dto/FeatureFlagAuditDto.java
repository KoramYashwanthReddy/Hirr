package com.hyrrapp.notification.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureFlagAuditDto {

    private Long id;
    private String flagKey;
    private String action;
    private String actor;
    private String previousStateJson;
    private String newStateJson;
    private String reason;
    private Long tenantId;
    private String correlationId;
    private LocalDateTime timestamp;
}

