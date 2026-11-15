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
@Table(name = "support_contract_baselines")
public class SupportContractBaselineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "baseline_id", nullable = false, unique = true, length = 64)
    private String baselineId;

    @Column(name = "contract_id", nullable = false, length = 64)
    private String contractId;

    @Column(name = "contract_type", nullable = false, length = 32)
    private String contractType; // API or EVENT

    @Column(name = "contract_version", nullable = false, length = 32)
    private String contractVersion;

    @Column(name = "baseline_hash", nullable = false, length = 128)
    private String baselineHash;

    @Column(name = "schema_content", nullable = false, columnDefinition = "TEXT")
    private String schemaContent;

    @Column(name = "approved_by", nullable = false, length = 128)
    private String approvedBy;

    @Column(name = "approved_at", nullable = false)
    private OffsetDateTime approvedAt;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

    @Column(name = "review_notes", length = 500)
    private String reviewNotes;

    @PrePersist
    public void prePersist() {
        if (approvedAt == null) {
            approvedAt = OffsetDateTime.now();
        }
        if (isActive == null) {
            isActive = true;
        }
        if (contractType == null) {
            contractType = "API";
        }
    }
}

