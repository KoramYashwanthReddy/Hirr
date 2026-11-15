package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationAuditDto {
    private String auditId;
    private String suiteId;
    private String eventType;
    private String actor;
    private String details;
    private OffsetDateTime timestamp;
}

