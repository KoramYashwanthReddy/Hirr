package com.hyrrapp.modules.recommendation.cache.config;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Enterprise configuration properties for Redis recommendation caching, TTL policies,
 * cache stampede protection, and jitter control.
 * Configured under prefix "hyrrapp.recommendation.cache".
 */
@Component
@ConfigurationProperties(prefix = "hyrrapp.recommendation.cache")
@Validated
@Getter
@Setter
public class RecommendationCacheProperties {

    /** Master switch for recommendation Redis caching */
    private boolean enabled = true;

    /** Enable single-flight distributed lock for stampede protection */
    private boolean stampedeLockEnabled = true;

    /** Maximum lock TTL in seconds during cache computation */
    @Min(1) @Max(60)
    private long stampedeLockTtlSeconds = 10;

    /** Wait interval in milliseconds when contending for stampede lock before retry/fallback */
    @Min(10) @Max(5000)
    private long stampedeLockWaitMs = 250;

    /** Enable jitter on TTL to avoid synchronized cache expiry waves */
    private boolean jitterEnabled = true;

    /** Maximum percentage of jitter applied to TTL (e.g., 10 means +/-10%) */
    @Min(0) @Max(50)
    private int jitterMaxPercent = 10;

    // --- Category-Specific TTL Policies (in seconds) ---

    /** Personalized job recommendations (30 min) */
    @Min(60) @Max(86400)
    private long personalizedJobsSeconds = 1800;

    /** Similar jobs and alternative opportunities (1 hour) */
    @Min(60) @Max(86400)
    private long similarJobsSeconds = 3600;

    /** Company recommendations (2 hours) */
    @Min(60) @Max(86400)
    private long companiesSeconds = 7200;

    /** People and network recommendations (1 hour) */
    @Min(60) @Max(86400)
    private long peopleSeconds = 3600;

    /** Skill recommendations and skill-gap analysis (2 hours) */
    @Min(60) @Max(86400)
    private long skillsSeconds = 7200;

    /** Candidate-to-job compatibility match (30 min) */
    @Min(60) @Max(86400)
    private long candidateMatchesSeconds = 1800;

    /** Recruiter candidate discovery (15 min) */
    @Min(60) @Max(86400)
    private long candidateDiscoverySeconds = 900;

    /** Recruiter hiring actions and task recommendations (5 min) */
    @Min(60) @Max(86400)
    private long hiringActionsSeconds = 300;

    /** Interview preparation recommendations (10 min) */
    @Min(60) @Max(86400)
    private long interviewPrepSeconds = 600;

    /** Ranking engine configuration and weights (4 hours) */
    @Min(300) @Max(86400)
    private long rankingConfigSeconds = 14400;

    /** Aggregated recommendation analytics snapshots (30 min) */
    @Min(60) @Max(86400)
    private long analyticsSeconds = 1800;

    /** Experiment configurations and active assignments (30 min) */
    @Min(60) @Max(86400)
    private long experimentsSeconds = 1800;

    /** Unified feed recommendations (15 min) */
    @Min(60) @Max(86400)
    private long unifiedFeedSeconds = 900;

    /** Empty result / negative caching TTL (2 min) */
    @Min(10) @Max(3600)
    private long emptyResultSeconds = 120;

    /**
     * Resolves the configured base TTL in seconds for a given recommendation category.
     *
     * @param category Recommendation category name or enum
     * @return Base TTL in seconds
     */
    public long getBaseTtlForCategory(String category) {
        if (category == null) return personalizedJobsSeconds;
        String normalized = category.trim().toUpperCase();

        return switch (normalized) {
            case "JOBS" -> personalizedJobsSeconds;
            case "SIMILAR_JOBS" -> similarJobsSeconds;
            case "COMPANIES" -> companiesSeconds;
            case "PEOPLE" -> peopleSeconds;
            case "SKILLS", "CAREER_GROWTH" -> skillsSeconds;
            case "CANDIDATES" -> candidateDiscoverySeconds;
            case "CANDIDATE_MATCHES" -> candidateMatchesSeconds;
            case "HIRING_ACTIONS" -> hiringActionsSeconds;
            case "INTERVIEW_PREPARATION" -> interviewPrepSeconds;
            case "RANKING", "RANKING_CONFIG" -> rankingConfigSeconds;
            case "ANALYTICS" -> analyticsSeconds;
            case "EXPERIMENTS" -> experimentsSeconds;
            case "UNIFIED", "UNIFIED_FEED" -> unifiedFeedSeconds;
            case "EMPTY_RESULT" -> emptyResultSeconds;
            default -> personalizedJobsSeconds;
        };
    }

    /**
     * Resolves the configured base TTL for a strongly-typed RecommendationCategory.
     */
    public long getBaseTtlForCategory(RecommendationCategory category) {
        if (category == null) return personalizedJobsSeconds;
        return getBaseTtlForCategory(category.name());
    }

    /**
     * Computes the final TTL in seconds with bounded random jitter applied (if enabled).
     * Prevents cache stampede and synchronized expiration cascades across high-volume keys.
     *
     * @param category Recommendation category
     * @return TTL in seconds with jitter applied
     */
    public long computeTtlWithJitter(String category) {
        long baseTtl = getBaseTtlForCategory(category);
        if (!jitterEnabled || jitterMaxPercent <= 0) {
            return baseTtl;
        }

        // Apply bounded jitter: +/- jitterMaxPercent
        double factor = (ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0) * (jitterMaxPercent / 100.0);
        long delta = Math.round(baseTtl * factor);
        return Math.max(10, baseTtl + delta);
    }

    /**
     * Strongly-typed overload for computeTtlWithJitter.
     */
    public long computeTtlWithJitter(RecommendationCategory category) {
        return computeTtlWithJitter(category != null ? category.name() : null);
    }
}
