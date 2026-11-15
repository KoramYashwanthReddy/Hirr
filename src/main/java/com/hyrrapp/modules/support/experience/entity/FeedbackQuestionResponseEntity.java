package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cx_question_responses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeedbackQuestionResponseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "response_id", referencedColumnName = "response_id", nullable = false)
    private FeedbackResponseEntity response;

    @Column(name = "question_id", nullable = false, length = 64)
    private String questionId;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "question_type", nullable = false, length = 32)
    private String questionType;

    @Column(name = "dimension", nullable = false, length = 64)
    private String dimension;

    @Column(name = "answer_value")
    private String answerValue;

    @Column(name = "numeric_score")
    private Double numericScore;

    @Column(name = "normalized_score")
    private Double normalizedScore;

    @Column(name = "text_comment", columnDefinition = "TEXT")
    private String textComment;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

