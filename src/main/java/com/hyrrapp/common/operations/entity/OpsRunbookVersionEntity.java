package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_runbook_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_ops_runbook_version", columnNames = {"runbook_id", "version"})
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRunbookVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_id", nullable = false, unique = true, length = 64)
    private String versionId;

    @Column(name = "runbook_id", nullable = false, length = 64)
    private String runbookId;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "content_json", nullable = false, columnDefinition = "TEXT")
    private String contentJson;

    @Column(name = "change_summary", nullable = false, length = 255)
    private String changeSummary;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_by", nullable = false, length = 255)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = "ACTIVE";
    }
}

