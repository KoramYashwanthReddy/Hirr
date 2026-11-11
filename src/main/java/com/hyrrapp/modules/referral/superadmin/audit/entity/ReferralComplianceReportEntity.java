package com.hyrrapp.modules.referral.superadmin.audit.entity;

import com.hyrrapp.modules.referral.superadmin.audit.enums.ComplianceReportType;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Append-only immutable record tracking generated compliance reports (Module 88).
 */
@Entity
@Table(
        name = "referral_compliance_reports",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_comp_rep_ref", columnNames = {"report_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_comp_rep_user", columnList = "requesting_user_id, created_at DESC"),
                @Index(name = "idx_ref_comp_rep_comp", columnList = "company_id, created_at DESC"),
                @Index(name = "idx_ref_comp_rep_type", columnList = "report_type, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralComplianceReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_reference", nullable = false, length = 64)
    private String reportReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 64)
    private ComplianceReportType reportType;

    @Enumerated(EnumType.STRING)
    @Column(name = "export_format", nullable = false, length = 32)
    @Builder.Default
    private ReportExportFormat exportFormat = ReportExportFormat.CSV;

    @Column(name = "requesting_user_id", nullable = false)
    private Long requestingUserId;

    @Column(name = "requesting_user_email", nullable = false)
    private String requestingUserEmail;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "filters_applied_json", columnDefinition = "TEXT")
    private String filtersAppliedJson;

    @Column(name = "record_count", nullable = false)
    @Builder.Default
    private Integer recordCount = 0;

    @Column(name = "file_checksum_sha256", length = 64)
    private String fileChecksumSha256;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "disclaimer_notes", columnDefinition = "TEXT")
    private String disclaimerNotes;

    @Column(name = "generated_at", nullable = false)
    @Builder.Default
    private LocalDateTime generatedAt = LocalDateTime.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PreUpdate
    public void onUpdate() {
        throw new UnsupportedOperationException("Compliance report audit records are append-only and immutable: UPDATE is prohibited.");
    }

    @PreRemove
    public void onRemove() {
        throw new UnsupportedOperationException("Compliance report audit records are append-only and immutable: DELETE is prohibited.");
    }
}

