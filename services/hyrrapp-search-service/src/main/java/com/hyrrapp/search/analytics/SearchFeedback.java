package com.hyrrapp.search.analytics;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Structured search quality feedback entity for HUSP (Module 56).
 * Captures explicit feedback bounded by predefined categories, completely omitting free-text comments
 * to enforce zero personal candidate information leakage.
 */
@Entity
@Table(name = "search_feedback_records")
@Getter
@Setter
@ToString
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feedback_id", nullable = false, unique = true, length = 64)
    private String feedbackId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "role_category", nullable = false, length = 50)
    private String roleCategory;

    @Column(nullable = false, length = 50)
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private SearchFeedbackCategory category;

    @Column(name = "session_ref", length = 64)
    private String sessionRef;

    @Column(name = "search_request_id", length = 64)
    private String searchRequestId;

    @Column(name = "rating_score")
    private Integer ratingScore;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
