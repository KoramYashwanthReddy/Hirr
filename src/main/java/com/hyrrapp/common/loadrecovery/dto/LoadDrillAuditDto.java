package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoadDrillAuditDto {
    private String auditId;
    private String experimentId;
    private String eventType;
    private String actor;
    private String details;
    private OffsetDateTime timestamp;
}

