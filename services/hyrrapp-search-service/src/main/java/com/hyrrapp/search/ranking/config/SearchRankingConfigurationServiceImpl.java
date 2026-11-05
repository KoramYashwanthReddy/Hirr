package com.hyrrapp.search.ranking.config;

import com.hyrrapp.search.ranking.SearchRankingProperties;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe, atomic implementation of {@link SearchRankingConfigurationService} (Module 30).
 *
 * <p>Key architectural properties:
 * <ul>
 *   <li><b>Atomic Snapshot Semantics:</b> Reads never block or synchronize. Active ranking queries
 *       read an immutable snapshot via an {@link AtomicReference}.</li>
 *   <li><b>Fail-Fast Validation & Invariant Protection:</b> Rejects non-finite floating point numbers,
 *       out-of-bounds parameters, and invalid invariant overrides (such as attempting to disable
 *       explicit sort preservation). On validation failure, the state remains completely untouched.</li>
 *   <li><b>Audit Trail:</b> Every mutation, flag toggle, or reset is logged through {@link SearchRankingAuditService}
 *       with actor, timestamp, previous value, new value, and outcome status.</li>
 *   <li><b>Profile & Environment Precedence:</b> Bootstraps directly from validated Spring Boot
 *       {@link SearchRankingProperties}, enabling application/profile YAML or environment variable
 *       overrides to form the authoritative baseline.</li>
 * </ul>
 */
@Slf4j
@Service
public class SearchRankingConfigurationServiceImpl implements SearchRankingConfigurationService {

    private final SearchRankingProperties initialProperties;
    private final SearchRankingAuditService auditService;

    private final AtomicReference<RankingConfigurationSnapshotDto> snapshotRef = new AtomicReference<>();
    private final AtomicLong versionCounter = new AtomicLong(1);

    @Autowired
    public SearchRankingConfigurationServiceImpl(
            SearchRankingProperties initialProperties,
            SearchRankingAuditService auditService) {
        this.initialProperties = initialProperties != null ? initialProperties : new SearchRankingProperties();
        this.auditService = auditService != null ? auditService : new SearchRankingAuditService();
    }

    public SearchRankingConfigurationServiceImpl() {
        this(new SearchRankingProperties(), new SearchRankingAuditService());
    }

    @PostConstruct
    public void initialize() {
        RankingConfigurationSnapshotDto initialSnapshot = mapFromProperties(initialProperties, 1, "SYSTEM_STARTUP");
        snapshotRef.set(initialSnapshot);
        log.info("Initialized HUSP Search Ranking Configuration (version=1, enabled={}, policy={})",
                initialSnapshot.isEnabled(), initialSnapshot.getDefaultPolicyId());
    }

    @Override
    public RankingConfigurationSnapshotDto getSnapshot() {
        RankingConfigurationSnapshotDto current = snapshotRef.get();
        if (current == null) {
            initialize();
            return snapshotRef.get();
        }
        return current;
    }

    @Override
    public boolean isRankingEnabled() {
        return getSnapshot().isEnabled();
    }

    @Override
    public boolean isCandidateRankingEnabled() {
        Boolean flag = getSnapshot().getFeatureFlags().get("candidate-ranking-enabled");
        return flag != null ? flag : true;
    }

    @Override
    public boolean isJobRankingEnabled() {
        Boolean flag = getSnapshot().getFeatureFlags().get("job-ranking-enabled");
        return flag != null ? flag : true;
    }

    @Override
    public boolean isCompanyRankingEnabled() {
        Boolean flag = getSnapshot().getFeatureFlags().get("company-ranking-enabled");
        return flag != null ? flag : true;
    }

    @Override
    public boolean isDocumentRankingEnabled() {
        Boolean flag = getSnapshot().getFeatureFlags().get("document-ranking-enabled");
        return flag != null ? flag : true;
    }

    @Override
    public boolean isCrossDomainDiversificationEnabled() {
        Boolean flag = getSnapshot().getFeatureFlags().get("cross-domain-diversification-enabled");
        return flag != null ? flag : true;
    }

    @Override
    public boolean isCrossDomainDeduplicationEnabled() {
        Boolean flag = getSnapshot().getFeatureFlags().get("cross-domain-deduplication-enabled");
        return flag != null ? flag : true;
    }

    @Override
    public SearchRankingProperties.CrossDomainProperties getCrossDomainProperties() {
        CrossDomainConfigDto dto = getSnapshot().getCrossDomain();
        return SearchRankingProperties.CrossDomainProperties.builder()
                .maxConsecutivePerDomain(dto != null && dto.getMaxConsecutivePerDomain() != null ? dto.getMaxConsecutivePerDomain() : 2)
                .maxConsecutivePerOrganization(dto != null && dto.getMaxConsecutivePerOrganization() != null ? dto.getMaxConsecutivePerOrganization() : 1)
                .maxLookaheadWindow(dto != null && dto.getMaxLookaheadWindow() != null ? dto.getMaxLookaheadWindow() : 6)
                .build();
    }

    @Override
    public Map<String, Boolean> getFeatureFlags() {
        return Map.copyOf(getSnapshot().getFeatureFlags());
    }

    @Override
    public synchronized RankingConfigurationSnapshotDto updateConfiguration(
            RankingConfigurationUpdateCommand command,
            String actorEmail) {

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "admin";
        if (command == null) {
            auditService.recordRejected(actor, "UPDATE_CONFIG", "ALL", "null", "Command cannot be null");
            throw new RankingConfigurationValidationException("Ranking configuration update command must not be null");
        }

        // Invariant guard: explicit sort preservation cannot be disabled
        if (command.getPreserveExplicitSortOrder() != null && !command.getPreserveExplicitSortOrder()) {
            auditService.recordRejected(actor, "UPDATE_CONFIG", "preserveExplicitSortOrder", "false",
                    "Explicit sort order preservation is a mandatory search invariant and cannot be disabled");
            throw new RankingConfigurationValidationException(
                    "Explicit sort order preservation is a mandatory search invariant and cannot be disabled"
            );
        }

        // Validate maxBoundedScore
        if (command.getMaxBoundedScore() != null) {
            double score = command.getMaxBoundedScore();
            if (!Double.isFinite(score) || score < 1.0d || score > 1_000_000.0d) {
                auditService.recordRejected(actor, "UPDATE_CONFIG", "maxBoundedScore", String.valueOf(score),
                        "maxBoundedScore must be a finite number between 1.0 and 1,000,000.0");
                throw new RankingConfigurationValidationException(
                        "maxBoundedScore must be a finite number between 1.0 and 1,000,000.0, got: " + score
                );
            }
        }

        // Validate cross domain
        if (command.getCrossDomain() != null) {
            validateCrossDomain(command.getCrossDomain(), actor);
        }

        // Validate weights
        if (command.getCandidateWeights() != null) {
            validateCandidateWeights(command.getCandidateWeights(), actor);
        }
        if (command.getJobWeights() != null) {
            validateJobWeights(command.getJobWeights(), actor);
        }
        if (command.getCompanyWeights() != null) {
            validateCompanyWeights(command.getCompanyWeights(), actor);
        }
        if (command.getDocumentWeights() != null) {
            validateDocumentWeights(command.getDocumentWeights(), actor);
        }

        // Validate feature flag keys if present
        if (command.getFeatureFlags() != null) {
            for (String key : command.getFeatureFlags().keySet()) {
                if (!isValidFeatureFlagKey(key)) {
                    auditService.recordRejected(actor, "UPDATE_CONFIG", "featureFlags." + key, "unknown",
                            "Unknown ranking feature flag key: " + key);
                    throw new RankingConfigurationValidationException("Unknown ranking feature flag key: " + key);
                }
            }
        }

        // Build new snapshot atomically
        RankingConfigurationSnapshotDto current = getSnapshot();
        long nextVersion = versionCounter.incrementAndGet();

        Map<String, Boolean> mergedFlags = new LinkedHashMap<>(current.getFeatureFlags());
        if (command.getFeatureFlags() != null) {
            for (Map.Entry<String, Boolean> entry : command.getFeatureFlags().entrySet()) {
                String normalized = normalizeFlagKey(entry.getKey());
                if (entry.getValue() != null) {
                    mergedFlags.put(normalized, entry.getValue());
                }
            }
        }

        CrossDomainConfigDto mergedCrossDomain = mergeCrossDomain(current.getCrossDomain(), command.getCrossDomain());
        CandidateWeightsConfigDto mergedCandidate = mergeCandidateWeights(current.getCandidateWeights(), command.getCandidateWeights());
        JobWeightsConfigDto mergedJob = mergeJobWeights(current.getJobWeights(), command.getJobWeights());
        CompanyWeightsConfigDto mergedCompany = mergeCompanyWeights(current.getCompanyWeights(), command.getCompanyWeights());
        DocumentWeightsConfigDto mergedDocument = mergeDocumentWeights(current.getDocumentWeights(), command.getDocumentWeights());

        RankingConfigurationSnapshotDto updated = RankingConfigurationSnapshotDto.builder()
                .enabled(command.getEnabled() != null ? command.getEnabled() : current.isEnabled())
                .defaultPolicyId(current.getDefaultPolicyId())
                .maxBoundedScore(command.getMaxBoundedScore() != null ? command.getMaxBoundedScore() : current.getMaxBoundedScore())
                .preserveExplicitSortOrder(true)
                .fallbackToRetrievalOrderOnStrategyFailure(command.getFallbackToRetrievalOrderOnStrategyFailure() != null
                        ? command.getFallbackToRetrievalOrderOnStrategyFailure()
                        : current.isFallbackToRetrievalOrderOnStrategyFailure())
                .featureFlags(Map.copyOf(mergedFlags))
                .crossDomain(mergedCrossDomain)
                .candidateWeights(mergedCandidate)
                .jobWeights(mergedJob)
                .companyWeights(mergedCompany)
                .documentWeights(mergedDocument)
                .version(nextVersion)
                .lastUpdated(Instant.now())
                .lastUpdatedBy(actor)
                .build();

        snapshotRef.set(updated);
        auditService.recordSuccess(actor, "UPDATE_CONFIG", "ALL", "v" + current.getVersion(), "v" + nextVersion,
                "Applied runtime ranking configuration update");

        log.info("Successfully updated HUSP ranking configuration (version={}, actor={})", nextVersion, actor);
        return updated;
    }

    @Override
    public synchronized RankingConfigurationSnapshotDto toggleFeatureFlag(String flagKey, boolean enabled, String actorEmail) {
        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "admin";
        if (flagKey == null || flagKey.isBlank() || !isValidFeatureFlagKey(flagKey)) {
            auditService.recordRejected(actor, "TOGGLE_FEATURE_FLAG", flagKey, String.valueOf(enabled),
                    "Unknown or blank ranking feature flag key: " + flagKey);
            throw new RankingConfigurationValidationException("Unknown ranking feature flag key: " + flagKey);
        }

        String normalizedKey = normalizeFlagKey(flagKey);
        RankingConfigurationSnapshotDto current = getSnapshot();
        Boolean previousValue = current.getFeatureFlags().get(normalizedKey);

        Map<String, Boolean> updatedFlags = new LinkedHashMap<>(current.getFeatureFlags());
        updatedFlags.put(normalizedKey, enabled);

        long nextVersion = versionCounter.incrementAndGet();
        RankingConfigurationSnapshotDto updated = RankingConfigurationSnapshotDto.builder()
                .enabled(current.isEnabled())
                .defaultPolicyId(current.getDefaultPolicyId())
                .maxBoundedScore(current.getMaxBoundedScore())
                .preserveExplicitSortOrder(current.isPreserveExplicitSortOrder())
                .fallbackToRetrievalOrderOnStrategyFailure(current.isFallbackToRetrievalOrderOnStrategyFailure())
                .featureFlags(Map.copyOf(updatedFlags))
                .crossDomain(current.getCrossDomain())
                .candidateWeights(current.getCandidateWeights())
                .jobWeights(current.getJobWeights())
                .companyWeights(current.getCompanyWeights())
                .documentWeights(current.getDocumentWeights())
                .version(nextVersion)
                .lastUpdated(Instant.now())
                .lastUpdatedBy(actor)
                .build();

        snapshotRef.set(updated);
        auditService.recordSuccess(actor, "TOGGLE_FEATURE_FLAG", normalizedKey,
                String.valueOf(previousValue), String.valueOf(enabled), "Toggled feature flag");

        log.info("Successfully toggled ranking feature flag [{}] to [{}] (actor={})", normalizedKey, enabled, actor);
        return updated;
    }

    @Override
    public synchronized RankingConfigurationSnapshotDto resetToDefaults(String actorEmail) {
        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "admin";
        RankingConfigurationSnapshotDto current = getSnapshot();
        long nextVersion = versionCounter.incrementAndGet();

        RankingConfigurationSnapshotDto resetSnapshot = mapFromProperties(initialProperties, nextVersion, actor);
        snapshotRef.set(resetSnapshot);

        auditService.recordSuccess(actor, "RESET_TO_DEFAULTS", "ALL", "v" + current.getVersion(), "v" + nextVersion,
                "Reset ranking configuration to Spring environment defaults");

        log.info("Reset HUSP ranking configuration to environment defaults (version={}, actor={})", nextVersion, actor);
        return resetSnapshot;
    }

    @Override
    public List<SearchRankingAuditRecord> getAuditLog() {
        return auditService.getRecentRecords();
    }

    private RankingConfigurationSnapshotDto mapFromProperties(
            SearchRankingProperties props,
            long version,
            String actor) {

        SearchRankingProperties.RankingFeatureFlags flags = props.getFeatureFlags() != null
                ? props.getFeatureFlags()
                : new SearchRankingProperties.RankingFeatureFlags();

        SearchRankingProperties.CrossDomainProperties cd = props.getCrossDomain() != null
                ? props.getCrossDomain()
                : new SearchRankingProperties.CrossDomainProperties();

        SearchRankingProperties.CandidateWeightProperties cand = props.getCandidate() != null
                ? props.getCandidate()
                : new SearchRankingProperties.CandidateWeightProperties();

        SearchRankingProperties.JobWeightProperties j = props.getJob() != null
                ? props.getJob()
                : new SearchRankingProperties.JobWeightProperties();

        SearchRankingProperties.CompanyWeightProperties comp = props.getCompany() != null
                ? props.getCompany()
                : new SearchRankingProperties.CompanyWeightProperties();

        SearchRankingProperties.DocumentWeightProperties doc = props.getDocument() != null
                ? props.getDocument()
                : new SearchRankingProperties.DocumentWeightProperties();

        CrossDomainConfigDto cdDto = CrossDomainConfigDto.builder()
                .maxConsecutivePerDomain(cd.getMaxConsecutivePerDomain())
                .maxConsecutivePerOrganization(cd.getMaxConsecutivePerOrganization())
                .maxLookaheadWindow(cd.getMaxLookaheadWindow())
                .build();

        CandidateWeightsConfigDto candDto = CandidateWeightsConfigDto.builder()
                .primarySkillMatchWeight(cand.getPrimarySkillMatchWeight())
                .synonymSkillMatchWeight(cand.getSynonymSkillMatchWeight())
                .maxSkillMatchBoost(cand.getMaxSkillMatchBoost())
                .headlinePhraseMatchWeight(cand.getHeadlinePhraseMatchWeight())
                .headlineTokenMatchWeight(cand.getHeadlineTokenMatchWeight())
                .maxHeadlineMatchBoost(cand.getMaxHeadlineMatchBoost())
                .locationAlignmentWeight(cand.getLocationAlignmentWeight())
                .build();

        JobWeightsConfigDto jobDto = JobWeightsConfigDto.builder()
                .titlePhraseMatchWeight(j.getTitlePhraseMatchWeight())
                .titleTokenMatchWeight(j.getTitleTokenMatchWeight())
                .titleSynonymMatchWeight(j.getTitleSynonymMatchWeight())
                .maxTitleMatchBoost(j.getMaxTitleMatchBoost())
                .primarySkillMatchWeight(j.getPrimarySkillMatchWeight())
                .synonymSkillMatchWeight(j.getSynonymSkillMatchWeight())
                .maxSkillMatchBoost(j.getMaxSkillMatchBoost())
                .departmentAlignmentWeight(j.getDepartmentAlignmentWeight())
                .locationOrModeAlignmentWeight(j.getLocationOrModeAlignmentWeight())
                .maxContextualAlignmentBoost(j.getMaxContextualAlignmentBoost())
                .build();

        CompanyWeightsConfigDto compDto = CompanyWeightsConfigDto.builder()
                .namePhraseMatchWeight(comp.getNamePhraseMatchWeight())
                .nameTokenMatchWeight(comp.getNameTokenMatchWeight())
                .nameSynonymMatchWeight(comp.getNameSynonymMatchWeight())
                .maxNameMatchBoost(comp.getMaxNameMatchBoost())
                .primaryIndustryMatchWeight(comp.getPrimaryIndustryMatchWeight())
                .synonymIndustryMatchWeight(comp.getSynonymIndustryMatchWeight())
                .maxIndustryMatchBoost(comp.getMaxIndustryMatchBoost())
                .locationAlignmentWeight(comp.getLocationAlignmentWeight())
                .descriptionMatchWeight(comp.getDescriptionMatchWeight())
                .build();

        DocumentWeightsConfigDto docDto = DocumentWeightsConfigDto.builder()
                .titlePhraseMatchWeight(doc.getTitlePhraseMatchWeight())
                .titleTokenMatchWeight(doc.getTitleTokenMatchWeight())
                .titleSynonymMatchWeight(doc.getTitleSynonymMatchWeight())
                .maxTitleMatchBoost(doc.getMaxTitleMatchBoost())
                .categoryMatchWeight(doc.getCategoryMatchWeight())
                .filenameMatchWeight(doc.getFilenameMatchWeight())
                .build();

        return RankingConfigurationSnapshotDto.builder()
                .enabled(props.isEnabled())
                .defaultPolicyId(props.getDefaultPolicyId())
                .maxBoundedScore(props.getMaxBoundedScore())
                .preserveExplicitSortOrder(true)
                .fallbackToRetrievalOrderOnStrategyFailure(props.isFallbackToRetrievalOrderOnStrategyFailure())
                .featureFlags(flags.toMap())
                .crossDomain(cdDto)
                .candidateWeights(candDto)
                .jobWeights(jobDto)
                .companyWeights(compDto)
                .documentWeights(docDto)
                .version(version)
                .lastUpdated(Instant.now())
                .lastUpdatedBy(actor)
                .build();
    }

    private void validateCrossDomain(CrossDomainConfigDto cd, String actor) {
        if (cd.getMaxConsecutivePerDomain() != null && (cd.getMaxConsecutivePerDomain() < 1 || cd.getMaxConsecutivePerDomain() > 10)) {
            auditService.recordRejected(actor, "UPDATE_CONFIG", "crossDomain.maxConsecutivePerDomain",
                    String.valueOf(cd.getMaxConsecutivePerDomain()), "Must be between 1 and 10");
            throw new RankingConfigurationValidationException("crossDomain.maxConsecutivePerDomain must be between 1 and 10");
        }
        if (cd.getMaxConsecutivePerOrganization() != null && (cd.getMaxConsecutivePerOrganization() < 1 || cd.getMaxConsecutivePerOrganization() > 5)) {
            auditService.recordRejected(actor, "UPDATE_CONFIG", "crossDomain.maxConsecutivePerOrganization",
                    String.valueOf(cd.getMaxConsecutivePerOrganization()), "Must be between 1 and 5");
            throw new RankingConfigurationValidationException("crossDomain.maxConsecutivePerOrganization must be between 1 and 5");
        }
        if (cd.getMaxLookaheadWindow() != null && (cd.getMaxLookaheadWindow() < 2 || cd.getMaxLookaheadWindow() > 20)) {
            auditService.recordRejected(actor, "UPDATE_CONFIG", "crossDomain.maxLookaheadWindow",
                    String.valueOf(cd.getMaxLookaheadWindow()), "Must be between 2 and 20");
            throw new RankingConfigurationValidationException("crossDomain.maxLookaheadWindow must be between 2 and 20");
        }
    }

    private void validateCandidateWeights(CandidateWeightsConfigDto w, String actor) {
        checkWeight("candidate.primarySkillMatchWeight", w.getPrimarySkillMatchWeight(), 5.0d, actor);
        checkWeight("candidate.synonymSkillMatchWeight", w.getSynonymSkillMatchWeight(), 3.0d, actor);
        checkWeight("candidate.maxSkillMatchBoost", w.getMaxSkillMatchBoost(), 10.0d, actor);
        checkWeight("candidate.headlinePhraseMatchWeight", w.getHeadlinePhraseMatchWeight(), 5.0d, actor);
        checkWeight("candidate.headlineTokenMatchWeight", w.getHeadlineTokenMatchWeight(), 3.0d, actor);
        checkWeight("candidate.maxHeadlineMatchBoost", w.getMaxHeadlineMatchBoost(), 5.0d, actor);
        checkWeight("candidate.locationAlignmentWeight", w.getLocationAlignmentWeight(), 2.0d, actor);
    }

    private void validateJobWeights(JobWeightsConfigDto w, String actor) {
        checkWeight("job.titlePhraseMatchWeight", w.getTitlePhraseMatchWeight(), 5.0d, actor);
        checkWeight("job.titleTokenMatchWeight", w.getTitleTokenMatchWeight(), 3.0d, actor);
        checkWeight("job.titleSynonymMatchWeight", w.getTitleSynonymMatchWeight(), 3.0d, actor);
        checkWeight("job.maxTitleMatchBoost", w.getMaxTitleMatchBoost(), 5.0d, actor);
        checkWeight("job.primarySkillMatchWeight", w.getPrimarySkillMatchWeight(), 5.0d, actor);
        checkWeight("job.synonymSkillMatchWeight", w.getSynonymSkillMatchWeight(), 3.0d, actor);
        checkWeight("job.maxSkillMatchBoost", w.getMaxSkillMatchBoost(), 10.0d, actor);
        checkWeight("job.departmentAlignmentWeight", w.getDepartmentAlignmentWeight(), 3.0d, actor);
        checkWeight("job.locationOrModeAlignmentWeight", w.getLocationOrModeAlignmentWeight(), 2.0d, actor);
        checkWeight("job.maxContextualAlignmentBoost", w.getMaxContextualAlignmentBoost(), 3.0d, actor);
    }

    private void validateCompanyWeights(CompanyWeightsConfigDto w, String actor) {
        checkWeight("company.namePhraseMatchWeight", w.getNamePhraseMatchWeight(), 5.0d, actor);
        checkWeight("company.nameTokenMatchWeight", w.getNameTokenMatchWeight(), 3.0d, actor);
        checkWeight("company.nameSynonymMatchWeight", w.getNameSynonymMatchWeight(), 3.0d, actor);
        checkWeight("company.maxNameMatchBoost", w.getMaxNameMatchBoost(), 5.0d, actor);
        checkWeight("company.primaryIndustryMatchWeight", w.getPrimaryIndustryMatchWeight(), 5.0d, actor);
        checkWeight("company.synonymIndustryMatchWeight", w.getSynonymIndustryMatchWeight(), 3.0d, actor);
        checkWeight("company.maxIndustryMatchBoost", w.getMaxIndustryMatchBoost(), 5.0d, actor);
        checkWeight("company.locationAlignmentWeight", w.getLocationAlignmentWeight(), 2.0d, actor);
        checkWeight("company.descriptionMatchWeight", w.getDescriptionMatchWeight(), 2.0d, actor);
    }

    private void validateDocumentWeights(DocumentWeightsConfigDto w, String actor) {
        checkWeight("document.titlePhraseMatchWeight", w.getTitlePhraseMatchWeight(), 5.0d, actor);
        checkWeight("document.titleTokenMatchWeight", w.getTitleTokenMatchWeight(), 3.0d, actor);
        checkWeight("document.titleSynonymMatchWeight", w.getTitleSynonymMatchWeight(), 3.0d, actor);
        checkWeight("document.maxTitleMatchBoost", w.getMaxTitleMatchBoost(), 5.0d, actor);
        checkWeight("document.categoryMatchWeight", w.getCategoryMatchWeight(), 5.0d, actor);
        checkWeight("document.filenameMatchWeight", w.getFilenameMatchWeight(), 3.0d, actor);
    }

    private void checkWeight(String name, Double value, double max, String actor) {
        if (value != null) {
            if (!Double.isFinite(value) || value < 0.0d || value > max) {
                auditService.recordRejected(actor, "UPDATE_CONFIG", name, String.valueOf(value),
                        "Weight must be a finite number between 0.0 and " + max);
                throw new RankingConfigurationValidationException(
                        name + " must be a finite number between 0.0 and " + max + ", got: " + value
                );
            }
        }
    }

    private CrossDomainConfigDto mergeCrossDomain(CrossDomainConfigDto base, CrossDomainConfigDto overrides) {
        if (overrides == null) return base;
        return CrossDomainConfigDto.builder()
                .maxConsecutivePerDomain(overrides.getMaxConsecutivePerDomain() != null ? overrides.getMaxConsecutivePerDomain() : base.getMaxConsecutivePerDomain())
                .maxConsecutivePerOrganization(overrides.getMaxConsecutivePerOrganization() != null ? overrides.getMaxConsecutivePerOrganization() : base.getMaxConsecutivePerOrganization())
                .maxLookaheadWindow(overrides.getMaxLookaheadWindow() != null ? overrides.getMaxLookaheadWindow() : base.getMaxLookaheadWindow())
                .build();
    }

    private CandidateWeightsConfigDto mergeCandidateWeights(CandidateWeightsConfigDto base, CandidateWeightsConfigDto overrides) {
        if (overrides == null) return base;
        return CandidateWeightsConfigDto.builder()
                .primarySkillMatchWeight(overrides.getPrimarySkillMatchWeight() != null ? overrides.getPrimarySkillMatchWeight() : base.getPrimarySkillMatchWeight())
                .synonymSkillMatchWeight(overrides.getSynonymSkillMatchWeight() != null ? overrides.getSynonymSkillMatchWeight() : base.getSynonymSkillMatchWeight())
                .maxSkillMatchBoost(overrides.getMaxSkillMatchBoost() != null ? overrides.getMaxSkillMatchBoost() : base.getMaxSkillMatchBoost())
                .headlinePhraseMatchWeight(overrides.getHeadlinePhraseMatchWeight() != null ? overrides.getHeadlinePhraseMatchWeight() : base.getHeadlinePhraseMatchWeight())
                .headlineTokenMatchWeight(overrides.getHeadlineTokenMatchWeight() != null ? overrides.getHeadlineTokenMatchWeight() : base.getHeadlineTokenMatchWeight())
                .maxHeadlineMatchBoost(overrides.getMaxHeadlineMatchBoost() != null ? overrides.getMaxHeadlineMatchBoost() : base.getMaxHeadlineMatchBoost())
                .locationAlignmentWeight(overrides.getLocationAlignmentWeight() != null ? overrides.getLocationAlignmentWeight() : base.getLocationAlignmentWeight())
                .build();
    }

    private JobWeightsConfigDto mergeJobWeights(JobWeightsConfigDto base, JobWeightsConfigDto overrides) {
        if (overrides == null) return base;
        return JobWeightsConfigDto.builder()
                .titlePhraseMatchWeight(overrides.getTitlePhraseMatchWeight() != null ? overrides.getTitlePhraseMatchWeight() : base.getTitlePhraseMatchWeight())
                .titleTokenMatchWeight(overrides.getTitleTokenMatchWeight() != null ? overrides.getTitleTokenMatchWeight() : base.getTitleTokenMatchWeight())
                .titleSynonymMatchWeight(overrides.getTitleSynonymMatchWeight() != null ? overrides.getTitleSynonymMatchWeight() : base.getTitleSynonymMatchWeight())
                .maxTitleMatchBoost(overrides.getMaxTitleMatchBoost() != null ? overrides.getMaxTitleMatchBoost() : base.getMaxTitleMatchBoost())
                .primarySkillMatchWeight(overrides.getPrimarySkillMatchWeight() != null ? overrides.getPrimarySkillMatchWeight() : base.getPrimarySkillMatchWeight())
                .synonymSkillMatchWeight(overrides.getSynonymSkillMatchWeight() != null ? overrides.getSynonymSkillMatchWeight() : base.getSynonymSkillMatchWeight())
                .maxSkillMatchBoost(overrides.getMaxSkillMatchBoost() != null ? overrides.getMaxSkillMatchBoost() : base.getMaxSkillMatchBoost())
                .departmentAlignmentWeight(overrides.getDepartmentAlignmentWeight() != null ? overrides.getDepartmentAlignmentWeight() : base.getDepartmentAlignmentWeight())
                .locationOrModeAlignmentWeight(overrides.getLocationOrModeAlignmentWeight() != null ? overrides.getLocationOrModeAlignmentWeight() : base.getLocationOrModeAlignmentWeight())
                .maxContextualAlignmentBoost(overrides.getMaxContextualAlignmentBoost() != null ? overrides.getMaxContextualAlignmentBoost() : base.getMaxContextualAlignmentBoost())
                .build();
    }

    private CompanyWeightsConfigDto mergeCompanyWeights(CompanyWeightsConfigDto base, CompanyWeightsConfigDto overrides) {
        if (overrides == null) return base;
        return CompanyWeightsConfigDto.builder()
                .namePhraseMatchWeight(overrides.getNamePhraseMatchWeight() != null ? overrides.getNamePhraseMatchWeight() : base.getNamePhraseMatchWeight())
                .nameTokenMatchWeight(overrides.getNameTokenMatchWeight() != null ? overrides.getNameTokenMatchWeight() : base.getNameTokenMatchWeight())
                .nameSynonymMatchWeight(overrides.getNameSynonymMatchWeight() != null ? overrides.getNameSynonymMatchWeight() : base.getNameSynonymMatchWeight())
                .maxNameMatchBoost(overrides.getMaxNameMatchBoost() != null ? overrides.getMaxNameMatchBoost() : base.getMaxNameMatchBoost())
                .primaryIndustryMatchWeight(overrides.getPrimaryIndustryMatchWeight() != null ? overrides.getPrimaryIndustryMatchWeight() : base.getPrimaryIndustryMatchWeight())
                .synonymIndustryMatchWeight(overrides.getSynonymIndustryMatchWeight() != null ? overrides.getSynonymIndustryMatchWeight() : base.getSynonymIndustryMatchWeight())
                .maxIndustryMatchBoost(overrides.getMaxIndustryMatchBoost() != null ? overrides.getMaxIndustryMatchBoost() : base.getMaxIndustryMatchBoost())
                .locationAlignmentWeight(overrides.getLocationAlignmentWeight() != null ? overrides.getLocationAlignmentWeight() : base.getLocationAlignmentWeight())
                .descriptionMatchWeight(overrides.getDescriptionMatchWeight() != null ? overrides.getDescriptionMatchWeight() : base.getDescriptionMatchWeight())
                .build();
    }

    private DocumentWeightsConfigDto mergeDocumentWeights(DocumentWeightsConfigDto base, DocumentWeightsConfigDto overrides) {
        if (overrides == null) return base;
        return DocumentWeightsConfigDto.builder()
                .titlePhraseMatchWeight(overrides.getTitlePhraseMatchWeight() != null ? overrides.getTitlePhraseMatchWeight() : base.getTitlePhraseMatchWeight())
                .titleTokenMatchWeight(overrides.getTitleTokenMatchWeight() != null ? overrides.getTitleTokenMatchWeight() : base.getTitleTokenMatchWeight())
                .titleSynonymMatchWeight(overrides.getTitleSynonymMatchWeight() != null ? overrides.getTitleSynonymMatchWeight() : base.getTitleSynonymMatchWeight())
                .maxTitleMatchBoost(overrides.getMaxTitleMatchBoost() != null ? overrides.getMaxTitleMatchBoost() : base.getMaxTitleMatchBoost())
                .categoryMatchWeight(overrides.getCategoryMatchWeight() != null ? overrides.getCategoryMatchWeight() : base.getCategoryMatchWeight())
                .filenameMatchWeight(overrides.getFilenameMatchWeight() != null ? overrides.getFilenameMatchWeight() : base.getFilenameMatchWeight())
                .build();
    }

    public static boolean isValidFeatureFlagKey(String key) {
        if (key == null) return false;
        String norm = key.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        return switch (norm) {
            case "candidaterankingenabled",
                 "jobrankingenabled",
                 "companyrankingenabled",
                 "documentrankingenabled",
                 "crossdomaindiversificationenabled",
                 "crossdomaindeduplicationenabled" -> true;
            default -> false;
        };
    }

    public static String normalizeFlagKey(String key) {
        if (key == null) return "";
        String norm = key.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        return switch (norm) {
            case "candidaterankingenabled" -> "candidate-ranking-enabled";
            case "jobrankingenabled" -> "job-ranking-enabled";
            case "companyrankingenabled" -> "company-ranking-enabled";
            case "documentrankingenabled" -> "document-ranking-enabled";
            case "crossdomaindiversificationenabled" -> "cross-domain-diversification-enabled";
            case "crossdomaindeduplicationenabled" -> "cross-domain-deduplication-enabled";
            default -> key;
        };
    }
}

