package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceControlDto {
    private Long id;
    private String controlId;
    private String name;
    private String description;
    private String component;
    private String implementationLocation;
    private String verificationMethod;
    private String ownerTeam;
    private String status;
    private Instant lastVerifiedAt;
    private Instant createdAt;
}

