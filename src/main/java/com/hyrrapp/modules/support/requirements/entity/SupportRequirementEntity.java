package com.hyrrapp.modules.support.requirements.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_requirements")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRequirementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "req_id", nullable = false, unique = true, length = 64)
    private String reqId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private RequirementCategory category;

    @Column(name = "business_objective", nullable = false, columnDefinition = "TEXT")
    private String businessObjective;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 32)
    private RequirementPriority priority;

    @Column(name = "responsible_domain", nullable = false, length = 128)
    private String responsibleDomain;

    @Column(name = "relevant_actors", nullable = false, length = 255)
    private String relevantActors;

    @Column(name = "preconditions", columnDefinition = "TEXT")
    private String preconditions;

    @Column(name = "expected_behavior", nullable = false, columnDefinition = "TEXT")
    private String expectedBehavior;

    @Column(name = "expected_outcome", nullable = false, columnDefinition = "TEXT")
    private String expectedOutcome;

    @Column(name = "dependencies", length = 500)
    private String dependencies;

    @Column(name = "security_considerations", columnDefinition = "TEXT")
    private String securityConsiderations;

    @Column(name = "acceptance_criteria", nullable = false, columnDefinition = "TEXT")
    private String acceptanceCriteria;

    @Column(name = "verification_method", nullable = false, length = 128)
    private String verificationMethod;

    @Column(name = "primary_module", nullable = false, length = 128)
    private String primaryModule;

    @Column(name = "supporting_modules", length = 255)
    private String supportingModules;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private RequirementStatus status = RequirementStatus.SPECIFIED;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

