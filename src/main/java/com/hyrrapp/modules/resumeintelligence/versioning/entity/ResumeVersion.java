package com.hyrrapp.modules.resumeintelligence.versioning.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProvenanceType;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable historical revision of a candidate's resume document.
 */
@Entity
@Table(name = "resume_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_versions_root_version", columnNames = {"root_document_id", "version_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Column(name = "candidate_id", insertable = false, updatable = false)
    private Long candidateId;

    public Long getCandidateId() {
        if (this.candidateId != null) return this.candidateId;
        return this.candidate != null ? this.candidate.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument document;

    @Column(name = "document_id", insertable = false, updatable = false)
    private Long documentId;

    public Long getDocumentId() {
        if (this.documentId != null) return this.documentId;
        return this.document != null ? this.document.getId() : null;
    }

    @Column(name = "root_document_id", nullable = false)
    private Long rootDocumentId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean current = false;

    @Column(name = "file_checksum", length = 64)
    private String fileChecksum;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "storage_reference", nullable = false, length = 500)
    private String storageReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 50)
    @Builder.Default
    private ProcessingStatus processingStatus = ProcessingStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "provenance_type", nullable = false, length = 50)
    @Builder.Default
    private ProvenanceType provenanceType = ProvenanceType.INITIAL_UPLOAD;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_version_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion parentVersion;

    @Column(name = "change_summary", length = 500)
    private String changeSummary;

    @Version
    @Column(name = "opt_lock_version", nullable = false)
    @Builder.Default
    private Long optLockVersion = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.current == null) this.current = false;
        if (this.processingStatus == null) this.processingStatus = ProcessingStatus.PENDING;
        if (this.provenanceType == null) this.provenanceType = ProvenanceType.INITIAL_UPLOAD;
        if (this.optLockVersion == null) this.optLockVersion = 0L;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

