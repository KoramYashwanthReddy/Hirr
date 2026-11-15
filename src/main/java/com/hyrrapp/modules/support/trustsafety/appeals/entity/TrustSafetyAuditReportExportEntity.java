package com.hyrrapp.modules.support.trustsafety.appeals.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_audit_report_exports", indexes = {
        @Index(name = "idx_tsare_export_ref", columnList = "export_reference"),
        @Index(name = "idx_tsare_requested_by", columnList = "requested_by_id"),
        @Index(name = "idx_tsare_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyAuditReportExportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "export_reference", nullable = false, unique = true, length = 64)
    private String exportReference;

    @Column(name = "report_type", nullable = false, length = 64)
    private String reportType; // APPEALS_SUMMARY, INVESTIGATIONS_METRICS, ENFORCEMENT_AUDIT, EVIDENCE_INTEGRITY_AUDIT, FULL_OPERATIONAL_QUALITY

    @Column(name = "requested_by_id", nullable = false, length = 64)
    private String requestedById;

    @Column(name = "requested_by_name", nullable = false, length = 255)
    private String requestedByName;

    @Column(name = "date_range_start")
    private LocalDateTime dateRangeStart;

    @Column(name = "date_range_end")
    private LocalDateTime dateRangeEnd;

    @Column(name = "filters_applied_json", columnDefinition = "TEXT")
    private String filtersAppliedJson;

    @Column(name = "record_count", nullable = false)
    @Builder.Default
    private Integer recordCount = 0;

    @Column(name = "file_format", nullable = false, length = 16)
    @Builder.Default
    private String fileFormat = "CSV";

    @Column(name = "download_status", nullable = false, length = 32)
    @Builder.Default
    private String downloadStatus = "GENERATED";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

