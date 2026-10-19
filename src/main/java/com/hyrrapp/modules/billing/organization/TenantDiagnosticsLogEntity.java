package com.hyrrapp.modules.billing.organization;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_tenant_diagnostics_logs",
        indexes = {
                @Index(name = "idx_tenant_diag_company", columnList = "company_id"),
                @Index(name = "idx_tenant_diag_account", columnList = "billing_account_id"),
                @Index(name = "idx_tenant_diag_status", columnList = "status"),
                @Index(name = "idx_tenant_diag_severity", columnList = "severity")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantDiagnosticsLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue_category", nullable = false, length = 50)
    private DiagnosticsIssueCategory issueCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    @Builder.Default
    private DiagnosticsSeverity severity = DiagnosticsSeverity.WARNING;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "remediation_suggestion", length = 1000)
    private String remediationSuggestion;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "OPEN";

    @Column(name = "detected_at", nullable = false)
    @Builder.Default
    private LocalDateTime detectedAt = LocalDateTime.now();

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @PrePersist
    protected void onCreate() {
        if (detectedAt == null) {
            detectedAt = LocalDateTime.now();
        }
        if (severity == null) {
            severity = DiagnosticsSeverity.WARNING;
        }
        if (status == null || status.isBlank()) {
            status = "OPEN";
        }
    }
}
