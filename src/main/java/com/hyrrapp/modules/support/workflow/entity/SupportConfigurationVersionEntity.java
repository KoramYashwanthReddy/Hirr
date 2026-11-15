package com.hyrrapp.modules.support.workflow.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_configuration_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_scv_version_id", columnNames = {"version_id"}),
                @UniqueConstraint(name = "uk_scv_config_version", columnNames = {"config_id", "version_number"})
        },
        indexes = {
                @Index(name = "idx_scv_version_id", columnList = "version_id"),
                @Index(name = "idx_scv_config_ver", columnList = "config_id, version_number DESC"),
                @Index(name = "idx_scv_published_at", columnList = "published_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportConfigurationVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_id", nullable = false, unique = true, length = 64)
    private String versionId;

    @Column(name = "config_id", nullable = false, length = 64)
    private String configId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "schema_version", nullable = false, length = 32)
    @Builder.Default
    private String schemaVersion = "1.0";

    @Column(name = "configuration_payload", nullable = false, columnDefinition = "TEXT")
    private String configurationPayload;

    @Column(name = "lifecycle_state", nullable = false, length = 32)
    @Builder.Default
    private String lifecycleState = "PUBLISHED";

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "diff_summary", columnDefinition = "TEXT")
    private String diffSummary;

    @Column(name = "published_by", nullable = false, length = 128)
    private String publishedBy;

    @CreationTimestamp
    @Column(name = "published_at", nullable = false, updatable = false)
    private LocalDateTime publishedAt;

    @Column(name = "previous_version_number")
    private Integer previousVersionNumber;
}

