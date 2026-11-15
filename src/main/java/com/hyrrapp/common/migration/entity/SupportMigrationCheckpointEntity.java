package com.hyrrapp.common.migration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_migration_checkpoints")
public class SupportMigrationCheckpointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checkpoint_id", nullable = false, unique = true, length = 64)
    private String checkpointId;

    @Column(name = "migration_id", nullable = false, length = 64)
    private String migrationId;

    @Column(name = "cursor_position", nullable = false, length = 128)
    private String cursorPosition;

    @Column(name = "last_committed_batch", nullable = false)
    private Integer lastCommittedBatch;

    @Column(name = "committed_record_count", nullable = false)
    private Integer committedRecordCount;

    @Column(name = "is_resumable", nullable = false)
    private Boolean isResumable;

    @Column(name = "checkpoint_metadata", columnDefinition = "TEXT")
    private String checkpointMetadata;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (cursorPosition == null) cursorPosition = "0";
        if (lastCommittedBatch == null) lastCommittedBatch = 0;
        if (committedRecordCount == null) committedRecordCount = 0;
        if (isResumable == null) isResumable = true;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

