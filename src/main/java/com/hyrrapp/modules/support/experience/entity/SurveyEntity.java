package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cx_surveys")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurveyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "survey_id", nullable = false, unique = true, length = 64)
    private String surveyId;

    @Column(name = "code", nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "purpose", nullable = false, length = 64)
    @Builder.Default
    private String purpose = "POST_RESOLUTION"; // POST_RESOLUTION, ONBOARDING, CSAT_PULSE, GENERAL

    @Column(name = "category_scope", nullable = false, length = 64)
    @Builder.Default
    private String categoryScope = "ALL";

    @Column(name = "triggering_event", nullable = false, length = 64)
    @Builder.Default
    private String triggeringEvent = "TICKET_RESOLVED"; // TICKET_RESOLVED, TICKET_CLOSED, MANUAL

    @Column(name = "channel", nullable = false, length = 32)
    @Builder.Default
    private String channel = "PORTAL"; // PORTAL, EMAIL, IN_APP

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, PUBLISHED, RETIRED

    @Column(name = "current_version", nullable = false)
    @Builder.Default
    private Integer currentVersion = 1;

    @Column(name = "default_csat_scale", nullable = false, length = 32)
    @Builder.Default
    private String defaultCsatScale = "FIVE_POINT"; // FIVE_POINT, SEVEN_POINT, NUMERIC_10

    @Column(name = "default_ces_scale", nullable = false, length = 32)
    @Builder.Default
    private String defaultCesScale = "SEVEN_POINT";

    @Column(name = "ces_direction", nullable = false, length = 32)
    @Builder.Default
    private String cesDirection = "HIGHER_IS_EASIER"; // HIGHER_IS_EASIER, HIGHER_IS_MORE_EFFORT

    @Column(name = "created_by_id")
    private Long createdById;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "survey", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SurveyQuestionEntity> questions = new ArrayList<>();

    @OneToMany(mappedBy = "survey", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SurveyVersionEntity> versions = new ArrayList<>();
}

