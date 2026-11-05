package com.hyrrapp.modules.search.abuse.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 84: Search Abuse Detection and Intelligent Query Protection.
 */
public final class SearchAbuseDtos {

    private SearchAbuseDtos() {}

    public enum SearchAbuseRiskLevel {
        NORMAL,
        LOW_RISK,
        SUSPICIOUS,
        HIGH_RISK,
        CONFIRMED_ABUSE
    }

    public enum SearchAbuseCategory {
        EXCESSIVE_RATE,
        SCRAPING,
        CANDIDATE_ENUMERATION,
        JOB_ENUMERATION,
        COMPLEX_QUERY_ABUSE,
        PAGINATION_ABUSE,
        SUGGESTION_ENUMERATION,
        EXPORT_ABUSE,
        CROSS_TENANT_ATTEMPT,
        UNAUTHORIZED_DISCOVERY
    }

    public enum SearchEnforcementAction {
        ALLOW,
        THROTTLE,
        CHALLENGE,
        TEMPORARY_RESTRICTION,
        SECURITY_REVIEW,
        BLOCK
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchSecurityIncidentDto {
        private String incidentId;
        private SearchAbuseCategory category;
        private SearchAbuseRiskLevel riskLevel;
        private SearchEnforcementAction enforcementAction;
        private String actorId;
        private Long tenantId;
        private String clientIp;
        private String operation;
        private List<String> evidenceSignals;
        private String details;
        private LocalDateTime timestamp;
        private String status; // DETECTED, MITIGATED, UNDER_REVIEW, RESOLVED
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchRestrictionDto {
        private String restrictionId;
        private String actorId;
        private String clientIp;
        private Long tenantId;
        private String scope; // e.g. "ALL_SEARCH", "PEOPLE_SEARCH", "EXPORTS", "SUGGESTIONS"
        private String reason;
        private SearchEnforcementAction action;
        private LocalDateTime issuedAt;
        private LocalDateTime expiresAt;
        private boolean active;
        private String reviewedBy;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchAbuseRuleConfigDto {
        private int maxRequestsPerMinuteGeneral;
        private int maxRequestsPerMinuteCandidates;
        private int maxRequestsPerMinuteSuggestions;
        private int maxRequestsPerMinuteExports;
        private int maxAstDepth;
        private int maxTermsLimit;
        private int maxWildcardsLimit;
        private int maxPageSizeLimit;
        private int maxPaginationWindow;
        private int scrapingVelocityThreshold;
        private boolean failSafeActive;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchAbuseOverviewDto {
        private long totalRequestsEvaluated;
        private long rateLimitViolations;
        private long suspiciousActivityCount;
        private long blockedRequests;
        private long complexityRejections;
        private int activeRestrictionsCount;
        private String redisStatus; // HEALTHY, DEGRADED, IN_MEMORY_FALLBACK
        private Map<String, Long> riskBreakdown;
        private Map<String, Long> categoryBreakdown;
        private List<SearchSecurityIncidentDto> recentIncidents;
        private SearchAbuseRuleConfigDto activeRules;
        private LocalDateTime calculatedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuerySecurityValidationRequestDto {
        private String query;
        private Integer pageSize;
        private Integer pageNumber;
        private String searchCategory;
        private Long tenantId;
        private String clientIp;
        private String actorId;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuerySecurityValidationResultDto {
        private boolean allowed;
        private SearchAbuseRiskLevel riskLevel;
        private SearchEnforcementAction recommendedAction;
        private int complexityScore;
        private int astDepth;
        private int termCount;
        private int wildcardCount;
        private List<String> flaggedViolations;
        private String reasonMessage;
        private String recommendedAlternative;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRestrictionRequestDto {
        private String actorId;
        private String clientIp;
        private Long tenantId;
        private String scope;
        private String reason;
        private SearchEnforcementAction action;
        private Integer durationMinutes;
    }
}

