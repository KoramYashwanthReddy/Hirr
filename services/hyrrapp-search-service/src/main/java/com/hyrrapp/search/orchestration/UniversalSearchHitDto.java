package com.hyrrapp.search.orchestration;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Normalized cross-domain search result representation for Universal Search Orchestration (Module 23).
 *
 * <p>Preserves domain identity ({@code entityType} + {@code entityId} -> {@code canonicalId}) so
 * distinct entity types with identical numeric IDs or titles can never collide.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UniversalSearchHitDto {

    /**
     * Globally unique canonical composite identifier (e.g. "job:501", "company:10", "candidate:10", "document:42").
     */
    private String canonicalId;

    /**
     * Canonical entity type code ("job", "company", "candidate", "document").
     */
    private String entityType;

    /**
     * Authoritative numeric entity identifier within its domain.
     */
    private Long entityId;

    /**
     * Sanitized primary display title.
     */
    private String title;

    /**
     * Sanitized secondary subtitle (e.g. company name for job, industry for company, headline for candidate, category for document).
     */
    private String subtitle;

    /**
     * Sanitized summary or snippet where available.
     */
    private String summary;

    /**
     * Sanitized location where applicable.
     */
    private String location;

    /**
     * Canonical frontend navigation path (e.g. "/jobs/501", "/companies/10", "/candidates/10", "/documents/42").
     */
    private String navigationPath;

    /**
     * 0-based rank position of this item within its own domain result list for the current page.
     */
    private int domainRank;

    /**
     * Deterministic domain priority order (1 = JOB, 2 = COMPANY, 3 = CANDIDATE, 4 = DOCUMENT).
     */
    private int domainPriority;

    /**
     * Domain-internal relevance score (when available). Not directly comparable across separate index families.
     */
    private Double rawScore;

    /**
     * Domain-relevant timestamp (postedAt for JOB, updatedAt for DOCUMENT) when available.
     */
    private LocalDateTime timestamp;

    /**
     * Approved, sanitized domain-specific display metadata.
     */
    private Map<String, Object> metadata;
}

