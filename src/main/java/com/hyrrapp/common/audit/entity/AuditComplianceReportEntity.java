package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_compliance_reports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditComplianceReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_id", nullable = false, unique = true, length = 64)
    private String reportId;

    @Column(name = "report_type", nullable = false, length = 64)
    private String reportType; // AUDIT_ACTIVITY, PRIVILEGED_ACCESS, COMPANY_ADMINISTRATION, EVIDENCE_INVENTORY, RETENTION_EXECUTION, INTEGRITY_VERIFICATION, COMPLIANCE_CONTROL_STATUS, SECURITY_EVENT_SUMMARY

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "reporting_period_start", nullable = false)
    private Instant reportingPeriodStart;

    @Column(name = "reporting_period_end", nullable = false)
    private Instant reportingPeriodEnd;

    @Column(name = "generated_by", nullable = false, length = 255)
    private String generatedBy;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "filters_json", columnDefinition = "TEXT")
    private String filtersJson;

    @Column(name = "completeness_status", nullable = false, length = 40)
    private String completenessStatus; // COMPLETE, PARTIAL_OUTSIDE_RETENTION, INSUFFICIENT_DATA

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus; // VERIFIED, UNVERIFIED

    @Column(name = "total_events_analyzed", nullable = false)
    private Integer totalEventsAnalyzed;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "summary_json", columnDefinition = "TEXT")
    private String summaryJson;

    @Column(name = "report_format", nullable = false, length = 32)
    private String reportFormat; // JSON, CSV

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (completenessStatus == null) {
            completenessStatus = "COMPLETE";
        }
        if (verificationStatus == null) {
            verificationStatus = "VERIFIED";
        }
        if (reportFormat == null) {
            reportFormat = "JSON";
        }
        if (totalEventsAnalyzed == null) {
            totalEventsAnalyzed = 0;
        }
        if (companyScope == null) {
            companyScope = "GLOBAL";
        }
    }
}

