package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cx_survey_options")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurveyOptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "option_id", nullable = false, unique = true, length = 64)
    private String optionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", referencedColumnName = "question_id", nullable = false)
    private SurveyQuestionEntity question;

    @Column(name = "option_code", nullable = false, length = 64)
    private String optionCode;

    @Column(name = "option_label", nullable = false)
    private String optionLabel;

    @Column(name = "score_value", nullable = false)
    @Builder.Default
    private Double scoreValue = 0.0;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

