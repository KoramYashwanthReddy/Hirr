package com.hyrrapp.modules.integration.governance.entity;

import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_integrity_verification_runs",
        indexes = {
                @Index(name = "idx_integ_verif_comp", columnList = "company_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationIntegrityVerificationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    @Builder.Default
    private IntegrationScope scope = IntegrationScope.PLATFORM;

    @Column(name = "total_records_checked", nullable = false)
    @Builder.Default
    private Long totalRecordsChecked = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private IntegrityVerificationStatus status;

    @Column(name = "last_verified_hash", length = 64)
    private String lastVerifiedHash;

    @Column(name = "tampered_record_id")
    private Long tamperedRecordId;

    @Column(name = "tampered_sequence_number")
    private Long tamperedSequenceNumber;

    @Column(name = "broken_link_details", length = 1000)
    private String brokenLinkDetails;

    @Column(name = "verified_by", nullable = false, length = 100)
    private String verifiedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.totalRecordsChecked == null) {
            this.totalRecordsChecked = 0L;
        }
        if (this.scope == null) {
            this.scope = IntegrationScope.PLATFORM;
        }
    }
}
