package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditEvidenceEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterEvidenceRequest {
    private String evidenceType;
    private String title;
    private String description;
    private Long companyId;
    private String companyScope;
    private String originatingSystem;
    private String evidenceFormat;
    private String contentPayload;
    private String retentionPolicyId;
}

