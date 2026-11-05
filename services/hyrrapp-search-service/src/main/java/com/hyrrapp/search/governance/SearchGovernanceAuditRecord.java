package com.hyrrapp.search.governance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Immutable audit record capturing search platform governance and administrative actions (Module 41).
 * Safe by design: contains strictly administrative metadata without secrets or user PII.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchGovernanceAuditRecord {

    private String auditId;
    private Instant timestamp;
    private String actor;
    private String action;
    private String targetResource;
    private String previousValue;
    private String newValue;
    private String status;
    private String details;
    private String correlationId;
}

