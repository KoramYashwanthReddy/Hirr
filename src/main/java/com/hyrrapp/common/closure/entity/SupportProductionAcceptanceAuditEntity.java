package com.hyrrapp.common.closure.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_production_acceptance_audits")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportProductionAcceptanceAuditEntity {

    @Id
    @Column(name = "audit_id", length = 64)
    private String auditId;

    @Column(name = "domain_id", length = 32, nullable = false)
    private String domainId;

    @Column(name = "domain_name", length = 128, nullable = false)
    private String domainName;

    @Column(name = "required_evidence", columnDefinition = "TEXT", nullable = false)
    private String requiredEvidence;

    @Column(name = "status", length = 32, nullable = false)
    private String status;

    @Column(name = "blocking_issues", length = 255)
    private String blockingIssues;

    @Column(name = "evidence_reference", length = 255)
    private String evidenceReference;

    @Column(name = "verified_by", length = 64, nullable = false)
    private String verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (verifiedAt == null) {
            verifiedAt = Instant.now();
        }
    }
}

