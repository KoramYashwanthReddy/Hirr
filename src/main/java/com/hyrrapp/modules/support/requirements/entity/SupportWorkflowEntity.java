package com.hyrrapp.modules.support.requirements.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_workflows")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportWorkflowEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_id", nullable = false, unique = true, length = 64)
    private String workflowId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private WorkflowCategory category;

    @Column(name = "participating_roles", nullable = false, length = 255)
    private String participatingRoles;

    @Column(name = "preconditions", nullable = false, columnDefinition = "TEXT")
    private String preconditions;

    @Column(name = "steps", nullable = false, columnDefinition = "TEXT")
    private String steps;

    @Column(name = "business_rules", nullable = false, columnDefinition = "TEXT")
    private String businessRules;

    @Column(name = "required_permissions", nullable = false, length = 255)
    private String requiredPermissions;

    @Column(name = "expected_outcomes", nullable = false, columnDefinition = "TEXT")
    private String expectedOutcomes;

    @Column(name = "error_paths", nullable = false, columnDefinition = "TEXT")
    private String errorPaths;

    @Column(name = "related_modules", nullable = false, length = 255)
    private String relatedModules;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

