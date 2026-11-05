package com.hyrrapp.notification.portability.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "notification_migration_checkpoints")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationMigrationCheckpointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "migration_version", nullable = false, length = 50)
    private String migrationVersion;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "applied_by", length = 100)
    private String appliedBy;

    @Column(name = "execution_time_ms", nullable = false)
    @Builder.Default
    private Long executionTimeMs = 0L;

    @Column(name = "integrity_status", nullable = false, length = 50)
    @Builder.Default
    private String integrityStatus = "PASSED";

    @Column(name = "checksum", length = 100)
    private String checksum;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

