package com.hyrrapp.modules.support.technical.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_investigation_entries",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sdie_entry_id", columnNames = {"entry_id"})
        },
        indexes = {
                @Index(name = "idx_sdie_case_id", columnList = "case_id"),
                @Index(name = "idx_sdie_entry_type", columnList = "entry_type"),
                @Index(name = "idx_sdie_visibility", columnList = "visibility"),
                @Index(name = "idx_sdie_created_at", columnList = "created_at ASC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticInvestigationEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_id", nullable = false, unique = true, length = 64)
    private String entryId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "entry_type", nullable = false, length = 64)
    private String entryType;

    @Column(name = "summary", nullable = false, length = 255)
    private String summary;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "visibility", nullable = false, length = 32)
    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    @Column(name = "author_id", nullable = false, length = 128)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 128)
    private String authorName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

