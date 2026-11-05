package com.hyrrapp.modules.recommendation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * Structured career insight derived from explicit, verified candidate profile data (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateCareerInsightDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String insightId;
    private String insightType; // e.g. "SKILL_GAP", "PROFILE_COMPLETENESS", "APPLICATION_MILESTONE", "UPCOMING_INTERVIEW", "PENDING_OFFER"
    private String title;
    private String explanation;
    private String suggestedAction;
    private String actionUrl;
    private Map<String, Object> supportingData;
    private Instant createdAt;
    private Instant expiresAt;
}

