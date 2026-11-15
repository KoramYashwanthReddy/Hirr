package com.hyrrapp.modules.support.analytics.executive.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_executive_export_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportExecutiveExportRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "export_id", nullable = false, unique = true, length = 64)
    private String exportId;

    @Column(name = "report_type", nullable = false, length = 64)
    private String reportType;

    @Column(name = "requested_by_id", nullable = false)
    private Long requestedById;

    @Column(name = "requested_by_email", nullable = false, length = 128)
    private String requestedByEmail;

    @Column(name = "company_scope", nullable = false, length = 64)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "format", nullable = false, length = 16)
    @Builder.Default
    private String format = "CSV";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "QUEUED"; // QUEUED, PROCESSING, COMPLETED, FAILED, EXPIRED, CANCELLED

    @Column(name = "record_count", nullable = false)
    @Builder.Default
    private Long recordCount = 0L;

    @Column(name = "file_size_bytes", nullable = false)
    @Builder.Default
    private Long fileSizeBytes = 0L;

    @Column(name = "storage_path", length = 512)
    private String storagePath;

    @Column(name = "sha256_hash", length = 64)
    private String sha256Hash;

    @Column(name = "filter_summary", columnDefinition = "TEXT")
    private String filterSummary;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;
}

