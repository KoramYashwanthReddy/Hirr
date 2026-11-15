package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_checklist_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsChecklistItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, unique = true, length = 64)
    private String itemId;

    @Column(name = "category", nullable = false, length = 64)
    private String category; // APPLICATION, DATABASE, SECURITY, OBSERVABILITY, RECOVERY, OPERATIONAL

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "verification_method", nullable = false, length = 64)
    private String verificationMethod; // AUTOMATED_INTEGRATION, EVIDENCE_INSPECTION, MANUAL_REVIEW, STATIC_ANALYSIS

    @Column(name = "is_required", nullable = false)
    private boolean required;

    @Column(name = "is_blocking", nullable = false)
    private boolean blocking;

    @Column(name = "integrated_module", nullable = false, length = 64)
    private String integratedModule;

    @Column(name = "status", nullable = false, length = 40)
    private String status; // ACTIVE, DEPRECATED

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = "ACTIVE";
        if (integratedModule == null) integratedModule = "CORE_PLATFORM";
    }
}

