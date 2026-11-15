package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoAuditLedgerDto {
    private Long id;
    private String eventId;
    private Long companyId;
    private String entityType;
    private String entityId;
    private String action;
    private String previousState;
    private String newState;
    private String actor;
    private String actorRole;
    private String sha256Checksum;
    private String metadataJson;
    private Instant createdAt;
}

