package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity(name = "AppComplianceControlEntity")
@Table(name = "app_compliance_controls")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceControlEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "control_id", length = 60, nullable = false, unique = true)
    private String controlId;

    @Column(name = "name", length = 150, nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "component", length = 100, nullable = false)
    private String component;

    @Column(name = "implementation_location", length = 200, nullable = false)
    private String implementationLocation;

    @Column(name = "verification_method", length = 80, nullable = false)
    private String verificationMethod; // AUTOMATED_ADAPTER, TEST_ASSERTION, STATIC_INSPECTION

    @Column(name = "owner_team", length = 80)
    @Builder.Default
    private String ownerTeam = "SecOps";

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "IMPLEMENTED"; // NOT_ASSESSED, NOT_IMPLEMENTED, IMPLEMENTED, EVIDENCE_PENDING, VERIFICATION_PENDING, VERIFIED, FAILED, EXCEPTION_APPROVED, NOT_APPLICABLE, STALE_EVIDENCE

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

