package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cx_feedback_responses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeedbackResponseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "response_id", nullable = false, unique = true, length = 64)
    private String responseId;

    @Column(name = "invitation_id", length = 64)
    private String invitationId;

    @Column(name = "ticket_reference", nullable = false, length = 32)
    private String ticketReference;

    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "customer_email", nullable = false, length = 128)
    private String customerEmail;

    @Column(name = "customer_name", length = 128)
    private String customerName;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "survey_id", nullable = false, length = 64)
    private String surveyId;

    @Column(name = "survey_version", nullable = false)
    @Builder.Default
    private Integer surveyVersion = 1;

    @Column(name = "raw_csat_score")
    private Double rawCsatScore;

    @Column(name = "normalized_csat_score")
    private Double normalizedCsatScore; // 0.0 to 100.0

    @Column(name = "raw_ces_score")
    private Double rawCesScore;

    @Column(name = "normalized_ces_score")
    private Double normalizedCesScore; // 0.0 to 100.0

    @Column(name = "ces_direction", nullable = false, length = 32)
    @Builder.Default
    private String cesDirection = "HIGHER_IS_EASIER";

    @Column(name = "general_comment", columnDefinition = "TEXT")
    private String generalComment;

    @Column(name = "sentiment", length = 32)
    @Builder.Default
    private String sentiment = "NEUTRAL"; // POSITIVE, NEUTRAL, NEGATIVE

    @Column(name = "channel", nullable = false, length = 32)
    @Builder.Default
    private String channel = "PORTAL";

    @Column(name = "submitted_at", nullable = false)
    @Builder.Default
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "response", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<FeedbackQuestionResponseEntity> questionResponses = new ArrayList<>();
}

