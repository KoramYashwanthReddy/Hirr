package com.hyrrapp.modules.support.analytics.bi.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_support_bi_export_jobs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBiExportJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "export_job_id", nullable = false, unique = true, length = 64)
    private String exportJobId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "dashboard_role", nullable = false, length = 64)
    private String dashboardRole;

    @Column(name = "report_type", nullable = false, length = 64)
    private String reportType;

    @Column(name = "export_format", nullable = false, length = 32)
    private String exportFormat;

    @Column(name = "requested_by_user_id", nullable = false)
    private Long requestedByUserId;

    @Column(name = "requested_by_email", nullable = false, length = 256)
    private String requestedByEmail;

    @Column(name = "filter_criteria_json", nullable = false, columnDefinition = "TEXT")
    private String filterCriteriaJson;

    @Column(name = "row_count", nullable = false)
    @Builder.Default
    private int rowCount = 0;

    @Column(name = "sha256_checksum", nullable = false, length = 128)
    private String sha256Checksum;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "sanitized_formula_cells", nullable = false)
    @Builder.Default
    private int sanitizedFormulaCells = 0;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

