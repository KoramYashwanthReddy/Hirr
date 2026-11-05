package com.hyrrapp.search.ranking;

import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Typed, startup-validated configuration properties for the HUSP Relevance Scoring and
 * Ranking Framework (Modules 25–30).
 *
 * <p>Supports hierarchical configuration across application defaults, profile YAML,
 * environment variables, and administrative runtime overrides.
 */
@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "hyrrapp.search.ranking")
public class SearchRankingProperties {

    public static final String DEFAULT_BASELINE_POLICY_ID = "BASELINE_RETRIEVAL_SCORE_V1";

    /**
     * Whether the baseline relevance scoring and ranking framework is active.
     */
    private boolean enabled = true;

    /**
     * Identifier of the active baseline ranking policy.
     */
    @NotBlank(message = "hyrrapp.search.ranking.defaultPolicyId must not be blank")
    private String defaultPolicyId = DEFAULT_BASELINE_POLICY_ID;

    /**
     * Upper bound applied to finite retrieval scores to prevent extreme floating-point skew (1.0..1_000_000.0).
     */
    @Min(value = 1, message = "maxBoundedScore must be >= 1.0")
    @Max(value = 1000000, message = "maxBoundedScore must be <= 1,000,000.0")
    private double maxBoundedScore = 10_000.0;

    /**
     * Mandatory invariant: explicit user-selected sorts (date_desc, salary_desc, title_asc, etc.)
     * must always take precedence over relevance scoring.
     */
    private boolean preserveExplicitSortOrder = true;

    /**
     * Whether to fall back safely to baseline retrieval-score ordering if an optional domain strategy throws an error.
     */
    private boolean fallbackToRetrievalOrderOnStrategyFailure = true;

    /**
     * Feature flags controlling individual domain ranking strategies and cross-domain processing.
     */
    private RankingFeatureFlags featureFlags = new RankingFeatureFlags();

    /**
     * Settings governing cross-domain deduplication, burst dampening, and lookahead windows.
     */
    private CrossDomainProperties crossDomain = new CrossDomainProperties();

    /**
     * Configurable weights and bounds for Candidate relevance scoring.
     */
    private CandidateWeightProperties candidate = new CandidateWeightProperties();

    /**
     * Configurable weights and bounds for Job relevance scoring.
     */
    private JobWeightProperties job = new JobWeightProperties();

    /**
     * Configurable weights and bounds for Company relevance scoring.
     */
    private CompanyWeightProperties company = new CompanyWeightProperties();

    /**
     * Configurable weights and bounds for Recruitment Document relevance scoring.
     */
    private DocumentWeightProperties document = new DocumentWeightProperties();

    @PostConstruct
    public void validateConfiguration() {
        if (defaultPolicyId == null || defaultPolicyId.isBlank()) {
            throw new IllegalArgumentException("hyrrapp.search.ranking.defaultPolicyId must not be null or blank");
        }
        if (!Double.isFinite(maxBoundedScore) || maxBoundedScore < 1.0 || maxBoundedScore > 1_000_000.0) {
            throw new IllegalArgumentException(
                    "hyrrapp.search.ranking.maxBoundedScore must be a finite number between 1.0 and 1000000.0, got: " + maxBoundedScore
            );
        }
        if (!preserveExplicitSortOrder) {
            throw new IllegalArgumentException(
                    "hyrrapp.search.ranking.preserveExplicitSortOrder must be true; relevance ranking must not override explicit user sort selections"
            );
        }
        if (crossDomain != null) {
            crossDomain.validate();
        }
        if (candidate != null) {
            candidate.validate();
        }
        if (job != null) {
            job.validate();
        }
        if (company != null) {
            company.validate();
        }
        if (document != null) {
            document.validate();
        }
    }

    /**
     * Feature flags controlling HUSP ranking and cross-domain capabilities.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingFeatureFlags {
        @Builder.Default private boolean candidateRankingEnabled = true;
        @Builder.Default private boolean jobRankingEnabled = true;
        @Builder.Default private boolean companyRankingEnabled = true;
        @Builder.Default private boolean documentRankingEnabled = true;
        @Builder.Default private boolean crossDomainDiversificationEnabled = true;
        @Builder.Default private boolean crossDomainDeduplicationEnabled = true;

        public Map<String, Boolean> toMap() {
            Map<String, Boolean> map = new LinkedHashMap<>();
            map.put("candidate-ranking-enabled", candidateRankingEnabled);
            map.put("job-ranking-enabled", jobRankingEnabled);
            map.put("company-ranking-enabled", companyRankingEnabled);
            map.put("document-ranking-enabled", documentRankingEnabled);
            map.put("cross-domain-diversification-enabled", crossDomainDiversificationEnabled);
            map.put("cross-domain-deduplication-enabled", crossDomainDeduplicationEnabled);
            return map;
        }

        public void setFlag(String key, boolean value) {
            String norm = normalizeKey(key);
            switch (norm) {
                case "candidaterankingenabled" -> this.candidateRankingEnabled = value;
                case "jobrankingenabled" -> this.jobRankingEnabled = value;
                case "companyrankingenabled" -> this.companyRankingEnabled = value;
                case "documentrankingenabled" -> this.documentRankingEnabled = value;
                case "crossdomaindiversificationenabled" -> this.crossDomainDiversificationEnabled = value;
                case "crossdomaindeduplicationenabled" -> this.crossDomainDeduplicationEnabled = value;
                default -> throw new IllegalArgumentException("Unknown ranking feature flag key: " + key);
            }
        }

        public boolean getFlag(String key) {
            String norm = normalizeKey(key);
            return switch (norm) {
                case "candidaterankingenabled" -> this.candidateRankingEnabled;
                case "jobrankingenabled" -> this.jobRankingEnabled;
                case "companyrankingenabled" -> this.companyRankingEnabled;
                case "documentrankingenabled" -> this.documentRankingEnabled;
                case "crossdomaindiversificationenabled" -> this.crossDomainDiversificationEnabled;
                case "crossdomaindeduplicationenabled" -> this.crossDomainDeduplicationEnabled;
                default -> throw new IllegalArgumentException("Unknown ranking feature flag key: " + key);
            };
        }

        private static String normalizeKey(String key) {
            if (key == null) return "";
            return key.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        }
    }

    /**
     * Cross-domain ranking, burst dampening, and lookahead window settings.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CrossDomainProperties {
        @Min(1) @Max(10)
        @Builder.Default private int maxConsecutivePerDomain = 2;

        @Min(1) @Max(5)
        @Builder.Default private int maxConsecutivePerOrganization = 1;

        @Min(2) @Max(20)
        @Builder.Default private int maxLookaheadWindow = 6;

        public void validate() {
            if (maxConsecutivePerDomain < 1 || maxConsecutivePerDomain > 10) {
                throw new IllegalArgumentException("maxConsecutivePerDomain must be between 1 and 10, got: " + maxConsecutivePerDomain);
            }
            if (maxConsecutivePerOrganization < 1 || maxConsecutivePerOrganization > 5) {
                throw new IllegalArgumentException("maxConsecutivePerOrganization must be between 1 and 5, got: " + maxConsecutivePerOrganization);
            }
            if (maxLookaheadWindow < 2 || maxLookaheadWindow > 20) {
                throw new IllegalArgumentException("maxLookaheadWindow must be between 2 and 20, got: " + maxLookaheadWindow);
            }
        }
    }

    /**
     * Candidate relevance strategy configurable weights.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CandidateWeightProperties {
        @Builder.Default private double primarySkillMatchWeight = 1.50d;
        @Builder.Default private double synonymSkillMatchWeight = 0.75d;
        @Builder.Default private double maxSkillMatchBoost = 4.50d;
        @Builder.Default private double headlinePhraseMatchWeight = 2.00d;
        @Builder.Default private double headlineTokenMatchWeight = 0.75d;
        @Builder.Default private double maxHeadlineMatchBoost = 2.00d;
        @Builder.Default private double locationAlignmentWeight = 0.50d;

        public void validate() {
            checkFiniteNonNegative("candidate.primarySkillMatchWeight", primarySkillMatchWeight, 5.0d);
            checkFiniteNonNegative("candidate.synonymSkillMatchWeight", synonymSkillMatchWeight, 3.0d);
            checkFiniteNonNegative("candidate.maxSkillMatchBoost", maxSkillMatchBoost, 10.0d);
            checkFiniteNonNegative("candidate.headlinePhraseMatchWeight", headlinePhraseMatchWeight, 5.0d);
            checkFiniteNonNegative("candidate.headlineTokenMatchWeight", headlineTokenMatchWeight, 3.0d);
            checkFiniteNonNegative("candidate.maxHeadlineMatchBoost", maxHeadlineMatchBoost, 5.0d);
            checkFiniteNonNegative("candidate.locationAlignmentWeight", locationAlignmentWeight, 2.0d);
        }
    }

    /**
     * Job relevance strategy configurable weights.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobWeightProperties {
        @Builder.Default private double titlePhraseMatchWeight = 2.50d;
        @Builder.Default private double titleTokenMatchWeight = 1.00d;
        @Builder.Default private double titleSynonymMatchWeight = 0.75d;
        @Builder.Default private double maxTitleMatchBoost = 2.50d;
        @Builder.Default private double primarySkillMatchWeight = 1.50d;
        @Builder.Default private double synonymSkillMatchWeight = 0.75d;
        @Builder.Default private double maxSkillMatchBoost = 4.50d;
        @Builder.Default private double departmentAlignmentWeight = 0.75d;
        @Builder.Default private double locationOrModeAlignmentWeight = 0.50d;
        @Builder.Default private double maxContextualAlignmentBoost = 1.25d;

        public void validate() {
            checkFiniteNonNegative("job.titlePhraseMatchWeight", titlePhraseMatchWeight, 5.0d);
            checkFiniteNonNegative("job.titleTokenMatchWeight", titleTokenMatchWeight, 3.0d);
            checkFiniteNonNegative("job.titleSynonymMatchWeight", titleSynonymMatchWeight, 3.0d);
            checkFiniteNonNegative("job.maxTitleMatchBoost", maxTitleMatchBoost, 5.0d);
            checkFiniteNonNegative("job.primarySkillMatchWeight", primarySkillMatchWeight, 5.0d);
            checkFiniteNonNegative("job.synonymSkillMatchWeight", synonymSkillMatchWeight, 3.0d);
            checkFiniteNonNegative("job.maxSkillMatchBoost", maxSkillMatchBoost, 10.0d);
            checkFiniteNonNegative("job.departmentAlignmentWeight", departmentAlignmentWeight, 3.0d);
            checkFiniteNonNegative("job.locationOrModeAlignmentWeight", locationOrModeAlignmentWeight, 2.0d);
            checkFiniteNonNegative("job.maxContextualAlignmentBoost", maxContextualAlignmentBoost, 3.0d);
        }
    }

    /**
     * Company relevance strategy configurable weights.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompanyWeightProperties {
        @Builder.Default private double namePhraseMatchWeight = 2.50d;
        @Builder.Default private double nameTokenMatchWeight = 1.00d;
        @Builder.Default private double nameSynonymMatchWeight = 0.75d;
        @Builder.Default private double maxNameMatchBoost = 2.50d;
        @Builder.Default private double primaryIndustryMatchWeight = 1.50d;
        @Builder.Default private double synonymIndustryMatchWeight = 0.75d;
        @Builder.Default private double maxIndustryMatchBoost = 2.25d;
        @Builder.Default private double locationAlignmentWeight = 0.50d;
        @Builder.Default private double descriptionMatchWeight = 0.50d;

        public void validate() {
            checkFiniteNonNegative("company.namePhraseMatchWeight", namePhraseMatchWeight, 5.0d);
            checkFiniteNonNegative("company.nameTokenMatchWeight", nameTokenMatchWeight, 3.0d);
            checkFiniteNonNegative("company.nameSynonymMatchWeight", nameSynonymMatchWeight, 3.0d);
            checkFiniteNonNegative("company.maxNameMatchBoost", maxNameMatchBoost, 5.0d);
            checkFiniteNonNegative("company.primaryIndustryMatchWeight", primaryIndustryMatchWeight, 5.0d);
            checkFiniteNonNegative("company.synonymIndustryMatchWeight", synonymIndustryMatchWeight, 3.0d);
            checkFiniteNonNegative("company.maxIndustryMatchBoost", maxIndustryMatchBoost, 5.0d);
            checkFiniteNonNegative("company.locationAlignmentWeight", locationAlignmentWeight, 2.0d);
            checkFiniteNonNegative("company.descriptionMatchWeight", descriptionMatchWeight, 2.0d);
        }
    }

    /**
     * Recruitment Document relevance strategy configurable weights.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentWeightProperties {
        @Builder.Default private double titlePhraseMatchWeight = 2.50d;
        @Builder.Default private double titleTokenMatchWeight = 1.00d;
        @Builder.Default private double titleSynonymMatchWeight = 0.75d;
        @Builder.Default private double maxTitleMatchBoost = 2.50d;
        @Builder.Default private double categoryMatchWeight = 1.50d;
        @Builder.Default private double filenameMatchWeight = 1.00d;

        public void validate() {
            checkFiniteNonNegative("document.titlePhraseMatchWeight", titlePhraseMatchWeight, 5.0d);
            checkFiniteNonNegative("document.titleTokenMatchWeight", titleTokenMatchWeight, 3.0d);
            checkFiniteNonNegative("document.titleSynonymMatchWeight", titleSynonymMatchWeight, 3.0d);
            checkFiniteNonNegative("document.maxTitleMatchBoost", maxTitleMatchBoost, 5.0d);
            checkFiniteNonNegative("document.categoryMatchWeight", categoryMatchWeight, 5.0d);
            checkFiniteNonNegative("document.filenameMatchWeight", filenameMatchWeight, 3.0d);
        }
    }

    private static void checkFiniteNonNegative(String name, double value, double upperBound) {
        if (!Double.isFinite(value) || value < 0.0d || value > upperBound) {
            throw new IllegalArgumentException(name + " must be a finite number between 0.0 and " + upperBound + ", got: " + value);
        }
    }
}
