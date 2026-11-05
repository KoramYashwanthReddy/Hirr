package com.hyrrapp.search.ranking.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Immutable audit record capturing ranking configuration and feature flag mutations (Module 30).
 * Safe by design: contains strictly administrative property names and values without any user PII.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchRankingAuditRecord {

    private String auditId;
    private Instant timestamp;
    private String actor;
    private String action;
    private String targetProperty;
    private String previousValue;
    private String newValue;
    private String status;
    private String details;
}

