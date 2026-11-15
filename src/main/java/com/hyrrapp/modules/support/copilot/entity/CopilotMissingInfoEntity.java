package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_missing_info")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotMissingInfoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_id", nullable = false, unique = true, length = 64)
    private String findingId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "missing_category", nullable = false, length = 64)
    private String missingCategory;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "why_it_matters", nullable = false, columnDefinition = "TEXT")
    private String whyItMatters;

    @Column(name = "suggested_question", nullable = false, columnDefinition = "TEXT")
    private String suggestedQuestion;

    @Column(name = "necessity", nullable = false, length = 32)
    @Builder.Default
    private String necessity = "REQUIRED"; // REQUIRED, OPTIONAL

    @Column(name = "supporting_context", columnDefinition = "TEXT")
    private String supportingContext;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, INCLUDED_IN_DRAFT, DISMISSED

    @Column(name = "dismissed_by", length = 128)
    private String dismissedBy;

    @Column(name = "dismissal_reason", columnDefinition = "TEXT")
    private String dismissalReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

