package com.hyrrapp.modules.support.security.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "support_security_findings")
public class SupportSecurityFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_id", nullable = false, unique = true, length = 32)
    private String findingId;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "cwe_code", nullable = false, length = 32)
    private String cweCode;

    @Column(name = "severity", nullable = false, length = 16)
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW, INFO

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "REMEDIATED"; // CONFIRMED, REMEDIATED, VERIFIED, FALSE_POSITIVE

    @Column(name = "affected_component", nullable = false, length = 256)
    private String affectedComponent;

    @Column(name = "remediation_details", columnDefinition = "TEXT")
    private String remediationDetails;

    @Column(name = "test_reference", length = 256)
    private String testReference;

    @Column(name = "detected_at", nullable = false)
    @Builder.Default
    private Instant detectedAt = Instant.now();

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "verified_by", length = 128)
    private String verifiedBy;
}

