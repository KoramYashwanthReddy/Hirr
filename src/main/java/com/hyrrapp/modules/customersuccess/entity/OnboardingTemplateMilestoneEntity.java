package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_onboarding_template_milestones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OnboardingTemplateMilestoneEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "milestone_def_id", nullable = false, unique = true, length = 64)
    private String milestoneDefId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", referencedColumnName = "template_id", nullable = false)
    private OnboardingTemplateEntity template;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "required_flag", nullable = false)
    @Builder.Default
    private Boolean requiredFlag = true;

    @Column(name = "default_owner_role", length = 64)
    @Builder.Default
    private String defaultOwnerRole = "CUSTOMER_SUCCESS_MANAGER";

    @Column(name = "offset_days", nullable = false)
    @Builder.Default
    private Integer offsetDays = 7;

    @Column(name = "category", length = 64)
    @Builder.Default
    private String category = "SETUP"; // SETUP, VERIFICATION, TEAM, WORKFLOW, ADOPTION, REVIEW

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

