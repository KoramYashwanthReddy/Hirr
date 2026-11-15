package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceAuditDto {
    private String auditId;
    private String campaignId;
    private String eventType;
    private String actor;
    private String details;
    private OffsetDateTime timestamp;
}

