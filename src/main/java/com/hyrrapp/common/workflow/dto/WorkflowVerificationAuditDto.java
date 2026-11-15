package com.hyrrapp.common.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowVerificationAuditDto {
    private Long id;
    private String auditId;
    private String runId;
    private String eventType;
    private String actor;
    private String details;
    private OffsetDateTime timestamp;
}

