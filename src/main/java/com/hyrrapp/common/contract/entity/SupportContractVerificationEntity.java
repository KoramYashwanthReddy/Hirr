package com.hyrrapp.common.contract.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_contract_verifications")
public class SupportContractVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_id", nullable = false, unique = true, length = 64)
    private String verificationId;

    @Column(name = "contract_id", nullable = false, length = 64)
    private String contractId;

    @Column(name = "contract_type", nullable = false, length = 32)
    private String contractType; // API or EVENT

    @Column(name = "verification_type", nullable = false, length = 32)
    private String verificationType; // PROVIDER, CONSUMER, COMPATIBILITY, SECURITY

    @Column(name = "status", nullable = false, length = 32)
    private String status; // PASSED, FAILED, BREAKING_CHANGE, REVIEW_REQUIRED, INSUFFICIENT_EVIDENCE

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "findings", columnDefinition = "TEXT")
    private String findings;

    @Column(name = "schema_diff", columnDefinition = "TEXT")
    private String schemaDiff;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;

    @PrePersist
    public void prePersist() {
        if (executedAt == null) {
            executedAt = OffsetDateTime.now();
        }
        if (durationMs == null) {
            durationMs = 0L;
        }
        if (contractType == null) {
            contractType = "API";
        }
        if (verificationType == null) {
            verificationType = "PROVIDER";
        }
        if (status == null) {
            status = "PASSED";
        }
        if (executedBy == null) {
            executedBy = "system-ci";
        }
    }
}

