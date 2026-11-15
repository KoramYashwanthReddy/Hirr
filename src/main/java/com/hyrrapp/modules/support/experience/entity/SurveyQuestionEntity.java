package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cx_survey_questions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurveyQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "question_id", nullable = false, unique = true, length = 64)
    private String questionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "survey_id", referencedColumnName = "survey_id", nullable = false)
    private SurveyEntity survey;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "question_type", nullable = false, length = 32)
    private String questionType; // CSAT_RATING, CUSTOMER_EFFORT_RATING, SINGLE_CHOICE, YES_NO, OPTIONAL_TEXT, NUMERIC_RATING

    @Column(name = "dimension", nullable = false, length = 64)
    @Builder.Default
    private String dimension = "OVERALL_SATISFACTION"; // OVERALL_SATISFACTION, RESOLUTION_SATISFACTION, COMMUNICATION_SATISFACTION, EASE_OF_GETTING_HELP, SOLUTION_CONFIDENCE

    @Column(name = "response_scale", nullable = false, length = 32)
    @Builder.Default
    private String responseScale = "FIVE_POINT"; // FIVE_POINT, SEVEN_POINT, NUMERIC_10

    @Column(name = "scale_min", nullable = false)
    @Builder.Default
    private Integer scaleMin = 1;

    @Column(name = "scale_max", nullable = false)
    @Builder.Default
    private Integer scaleMax = 5;

    @Column(name = "scale_low_label", length = 64)
    private String scaleLowLabel;

    @Column(name = "scale_high_label", length = 64)
    private String scaleHighLabel;

    @Column(name = "scale_direction", nullable = false, length = 32)
    @Builder.Default
    private String scaleDirection = "HIGHER_IS_EASIER"; // HIGHER_IS_EASIER, HIGHER_IS_MORE_EFFORT

    @Column(name = "required_flag", nullable = false)
    @Builder.Default
    private Boolean requiredFlag = true;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @Column(name = "options_json", columnDefinition = "TEXT")
    private String optionsJson;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SurveyOptionEntity> options = new ArrayList<>();
}

