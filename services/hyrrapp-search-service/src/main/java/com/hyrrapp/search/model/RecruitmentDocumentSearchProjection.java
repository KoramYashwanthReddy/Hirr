package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_document_projections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentDocumentSearchProjection {

    @Id
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(name = "document_category", nullable = false, length = 50)
    private String documentCategory;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "candidate_id")
    private Long candidateId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "owner_id")
    private Long ownerId;

    @Column(name = "original_filename")
    private String originalFilename;

    @Column(name = "mime_type", length = 100)
    private String mimeType;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "file_checksum", length = 64)
    private String fileChecksum;

    @Builder.Default
    @Column(name = "verification_status", length = 50)
    private String verificationStatus = "UNVERIFIED";

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Builder.Default
    @Column(name = "is_public", nullable = false)
    private Boolean isPublic = false;

    @Column(name = "content_summary", columnDefinition = "TEXT")
    private String contentSummary;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

