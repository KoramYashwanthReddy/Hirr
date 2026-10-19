package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Universal, transparent explanation envelope answering: "Why am I seeing this recommendation?"
 * Strictly grounded in authoritative evidence without fabricated weights or deceptive certainty.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecommendationExplanationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Unique recommendation identifier (e.g. "job:101", "cand:202", "act:303") */
    private String recommendationId;

    /** Database entity target ID */
    private Long targetId;

    /** Classification category */
    private RecommendationCategory category;

    /** Overall score emitted by the source engine or ranking pipeline */
    private Double score;

    /** Explicit score semantics */
    private ScoreSemantics scoreSemantics;

    /** Concise single-sentence summary headline (e.g. "Strong Match: 4 of 5 required skills matched & location aligned") */
    private String headline;

    /** Narrative explanation detailing key reasons why this recommendation was surfaced */
    private String summary;

    /** Structured evidence factors breakdown */
    @Builder.Default
    private List<ExplanationFactorDto> factors = new ArrayList<>();

    /** Key matched attributes (e.g. skills, work mode, company domain) */
    @Builder.Default
    private Map<String, Object> matchedAttributes = new HashMap<>();

    /** Requirements that could not be verified from available profile records */
    @Builder.Default
    private List<String> unverifiedOrMissing = new ArrayList<>();

    /** Signals from Module 21 (ranking boosts) and Module 22 (freshness/fatigue adjustments) */
    @Builder.Default
    private Map<String, Object> rankingSignals = new HashMap<>();

    /** Confidence level: HIGH, MEDIUM, LOW, or INSUFFICIENT_DATA */
    private String confidenceLevel;

    /** Ethical, fairness, and non-automation caveats */
    @Builder.Default
    private List<String> caveatsAndFairness = new ArrayList<>();

    /** Timestamp of explanation evaluation */
    private LocalDateTime generatedAt;

    /** Engine version */
    @Builder.Default
    private String engineVersion = "v23.1.0";
}
