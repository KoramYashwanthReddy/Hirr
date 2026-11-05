package com.hyrrapp.search.analytics;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Anonymized, privacy-safe analytics event entity for HUSP (Module 56).
 * Persists interaction metrics without storing raw search query text, candidate names,
 * email addresses, or individual candidate identifiers.
 */
@Entity
@Table(name = "search_analytics_events")
@Getter
@Setter
@ToString
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchAnalyticsEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private SearchAnalyticsEventType eventType;

    @Column(nullable = false, length = 50)
    private String domain;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "role_category", nullable = false, length = 50)
    private String roleCategory;

    @Column(name = "session_ref", length = 64)
    private String sessionRef;

    @Builder.Default
    @Column(name = "result_count", nullable = false)
    private Integer resultCount = 0;

    @Builder.Default
    @Column(name = "latency_ms", nullable = false)
    private Long latencyMs = 0L;

    @Builder.Default
    @Column(name = "applied_filter_count", nullable = false)
    private Integer appliedFilterCount = 0;

    @Builder.Default
    @Column(name = "is_zero_result", nullable = false)
    private Boolean isZeroResult = false;

    @Builder.Default
    @Column(name = "is_refinement", nullable = false)
    private Boolean isRefinement = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

