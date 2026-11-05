package com.hyrrapp.modules.search.export.entity;

import com.hyrrapp.modules.search.export.enums.ExportFileFormat;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import com.hyrrapp.modules.search.export.enums.ExportScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_export_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchExportJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true, length = 64)
    private String jobId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    @Builder.Default
    private Long tenantId = 0L;

    @Column(name = "export_name", nullable = false, length = 255)
    private String exportName;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_format", nullable = false, length = 20)
    private ExportFileFormat fileFormat;

    @Enumerated(EnumType.STRING)
    @Column(name = "export_scope", nullable = false, length = 30)
    private ExportScope exportScope;

    @Column(name = "search_query_snapshot_json", columnDefinition = "TEXT")
    private String searchQuerySnapshotJson;

    @Column(name = "selected_ids_json", columnDefinition = "TEXT")
    private String selectedIdsJson;

    @Column(name = "selected_columns_json", columnDefinition = "TEXT")
    private String selectedColumnsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ExportJobStatus status = ExportJobStatus.REQUESTED;

    @Column(name = "total_records", nullable = false)
    @Builder.Default
    private Integer totalRecords = 0;

    @Column(name = "processed_records", nullable = false)
    @Builder.Default
    private Integer processedRecords = 0;

    @Column(name = "progress_percent", nullable = false)
    @Builder.Default
    private Integer progressPercent = 0;

    @Column(name = "error_category", length = 100)
    private String errorCategory;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "report_id", length = 64)
    private String reportId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = ExportJobStatus.REQUESTED;
        }
        if (expiresAt == null) {
            expiresAt = createdAt.plusDays(30);
        }
    }
}

