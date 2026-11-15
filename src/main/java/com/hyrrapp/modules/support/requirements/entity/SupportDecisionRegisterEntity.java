package com.hyrrapp.modules.support.requirements.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_decision_register")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDecisionRegisterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_id", nullable = false, unique = true, length = 64)
    private String decisionId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private DecisionCategory category;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "impact", nullable = false, columnDefinition = "TEXT")
    private String impact;

    @Column(name = "affected_requirements", nullable = false, length = 255)
    private String affectedRequirements;

    @Column(name = "options_considered", nullable = false, columnDefinition = "TEXT")
    private String optionsConsidered;

    @Column(name = "next_action", nullable = false, columnDefinition = "TEXT")
    private String nextAction;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

