package com.hyrrapp.modules.support.trustsafety.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_related_entities", indexes = {
        @Index(name = "idx_tsre_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsre_entity_type_id", columnList = "entity_type, entity_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyRelatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType; // USER, COMPANY, JOB, RECRUITER, SUPPORT_CASE, PLATFORM_RESOURCE

    @Column(name = "entity_id", nullable = false, length = 128)
    private String entityId;

    @Column(name = "entity_name", length = 255)
    private String entityName;

    @Column(name = "relationship_role", nullable = false, length = 64)
    @Builder.Default
    private String relationshipRole = "SUBJECT"; // SUBJECT, REPORTED_ENTITY, REPORTER, WITNESS, AFFECTED_PARTY, RELATED_ENTITY

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by_id", length = 64)
    private String createdById;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

