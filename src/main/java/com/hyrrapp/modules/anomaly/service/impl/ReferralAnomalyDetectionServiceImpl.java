package com.hyrrapp.modules.anomaly.service.impl;

import com.hyrrapp.modules.anomaly.dto.*;
import com.hyrrapp.modules.anomaly.entity.ReferralAnomalyFindingEntity;
import com.hyrrapp.modules.anomaly.entity.ReferralAnomalyRuleEntity;
import com.hyrrapp.modules.anomaly.entity.ReferralContextObservationEntity;
import com.hyrrapp.modules.anomaly.model.*;
import com.hyrrapp.modules.anomaly.repository.ReferralAnomalyFindingRepository;
import com.hyrrapp.modules.anomaly.repository.ReferralAnomalyRuleRepository;
import com.hyrrapp.modules.anomaly.repository.ReferralContextObservationRepository;
import com.hyrrapp.modules.anomaly.service.ReferralAnomalyDetectionService;
import com.hyrrapp.modules.anomaly.util.DeviceSignalNormalizer;
import com.hyrrapp.modules.anomaly.util.TrustedNetworkResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralAnomalyDetectionServiceImpl implements ReferralAnomalyDetectionService {

    private final ReferralAnomalyRuleRepository ruleRepository;
    private final ReferralContextObservationRepository observationRepository;
    private final ReferralAnomalyFindingRepository findingRepository;
    private final TrustedNetworkResolver networkResolver;
    private final DeviceSignalNormalizer deviceNormalizer;

    @Override
    @Transactional
    public AnomalyEvaluationResponse evaluateAnomaly(AnomalyEvaluationRequest request) {
        if (request == null || request.getSubjectId() == null || request.getSubjectId().isBlank()) {
            throw new IllegalArgumentException("Subject ID is required for anomaly evaluation");
        }

        String subjectId = request.getSubjectId().trim();
        String subjectType = request.getSubjectType() != null ? request.getSubjectType().trim() : "ACCOUNT";
        String activityType = request.getActivityType() != null ? request.getActivityType().trim() : "ALL";
        Long companyId = request.getCompanyId();

        // 1. Resolve & normalize technical metadata
        String clientIp = request.getRawIp() != null ? networkResolver.normalizeIp(request.getRawIp()) : "127.0.0.1";
        String networkPrefix = networkResolver.computeNetworkPrefix(clientIp);
        String networkHmac = networkResolver.computeHmac(clientIp);
        String clientIdHmac = deviceNormalizer.computeClientHmac(request.getRawClientId());

        String browserFamily = deviceNormalizer.parseBrowserFamily(request.getUserAgent());
        String osFamily = deviceNormalizer.parseOsFamily(request.getUserAgent());
        DeviceCategory deviceCategory = deviceNormalizer.parseDeviceCategory(request.getUserAgent());

        LocalDateTime now = LocalDateTime.now();

        // 2. Classify technical context against historical baseline
        List<ReferralContextObservationEntity> previousObs = observationRepository
                .findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(subjectId, now.minusDays(30));

        ContextClassification classification;
        if (request.getRawIp() == null && request.getUserAgent() == null) {
            classification = ContextClassification.INSUFFICIENT_DATA;
        } else if (previousObs.isEmpty()) {
            classification = ContextClassification.NEW_CONTEXT;
        } else {
            ReferralContextObservationEntity latest = previousObs.get(0);
            boolean browserChanged = !Objects.equals(latest.getBrowserFamily(), browserFamily);
            boolean deviceChanged = latest.getDeviceCategory() != deviceCategory;
            boolean netChanged = !Objects.equals(latest.getNetworkPrefix(), networkPrefix);

            if (browserChanged || deviceChanged || netChanged) {
                classification = ContextClassification.CHANGED_CONTEXT;
            } else {
                classification = ContextClassification.KNOWN_CONTEXT;
            }
        }

        // 3. Persist context observation with 30-day retention
        ReferralContextObservationEntity observation = ReferralContextObservationEntity.builder()
                .observationReference("OBS-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                .companyId(companyId)
                .subjectType(subjectType)
                .subjectId(subjectId)
                .sessionId(request.getSessionId())
                .clientIdHmac(clientIdHmac)
                .browserFamily(browserFamily)
                .osFamily(osFamily)
                .deviceCategory(deviceCategory)
                .networkPrefix(networkPrefix)
                .networkHmac(networkHmac)
                .hmacKeyVersion(networkResolver.getHmacKeyVersion())
                .contextClassification(classification)
                .activityType(activityType)
                .observedAt(now)
                .retentionUntil(now.plusDays(30))
                .build();

        observationRepository.save(observation);

        // 4. Evaluate active anomaly rules
        List<ReferralAnomalyRuleEntity> activeRules = ruleRepository.findActiveRulesForActivity(activityType);
        if (activeRules.isEmpty()) {
            activeRules = getDefaultFallbackRules(activityType);
        }

        List<ReferralAnomalyFindingDto> findings = new ArrayList<>();

        for (ReferralAnomalyRuleEntity rule : activeRules) {
            LocalDateTime windowStart = now.minusSeconds(rule.getWindowSeconds());

            // Deduplication: Avoid generating duplicate findings for the same rule & subject in window
            Optional<ReferralAnomalyFindingEntity> existing = findingRepository
                    .findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(subjectId, rule.getRuleCode(), windowStart);
            if (existing.isPresent()) {
                findings.add(toFindingDto(existing.get()));
                continue;
            }

            ReferralAnomalyFindingEntity finding = evaluateRule(
                    rule, subjectId, subjectType, companyId, activityType,
                    classification, deviceCategory, browserFamily, networkHmac, clientIdHmac,
                    windowStart, request.getCorrelationId(), now
            );

            if (finding != null) {
                findingRepository.save(finding);
                findings.add(toFindingDto(finding));
            }
        }

        // 5. Evaluate Multi-Signal Correlation if >= 2 findings
        if (findings.size() >= 2) {
            String multiRuleCode = "RULE_MULTI_SIGNAL_CORRELATION";
            LocalDateTime multiWindow = now.minusHours(1);
            if (findingRepository.findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(subjectId, multiRuleCode, multiWindow).isEmpty()) {
                ReferralAnomalyFindingEntity multiFinding = ReferralAnomalyFindingEntity.builder()
                        .findingReference("ANM-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                        .companyId(companyId)
                        .subjectType(subjectType)
                        .subjectId(subjectId)
                        .ruleCode(multiRuleCode)
                        .ruleVersion(1)
                        .anomalyCategory(AnomalyCategory.MULTI_SIGNAL_ANOMALY)
                        .severity(AnomalySeverity.HIGH)
                        .title("Multi-Signal Technical Anomaly Correlation")
                        .explanation("Observed co-occurrence of " + findings.size() + " distinct technical anomaly findings within rolling window.")
                        .evidenceSummary("{\"correlated_findings_count\":" + findings.size() + ",\"categories\":\"" + findings.stream().map(f -> f.getAnomalyCategory().name()).toList() + "\"}")
                        .dataSufficiency(DataSufficiency.COMPLETE)
                        .observationWindowSeconds(3600)
                        .correlationId(request.getCorrelationId())
                        .detectedAt(now)
                        .reviewed(false)
                        .build();

                findingRepository.save(multiFinding);
                findings.add(toFindingDto(multiFinding));
            }
        }

        boolean elevatedConcern = findings.stream().anyMatch(f ->
                f.getSeverity() == AnomalySeverity.HIGH || f.getSeverity() == AnomalySeverity.CRITICAL);

        String summary = findings.isEmpty()
                ? "No technical or behavioral anomalies detected for context."
                : "Identified " + findings.size() + " anomaly finding(s). Elevated concern: " + elevatedConcern + ".";

        return AnomalyEvaluationResponse.builder()
                .subjectId(subjectId)
                .contextClassification(classification)
                .deviceCategory(deviceCategory)
                .browserFamily(browserFamily)
                .osFamily(osFamily)
                .networkPrefix(networkPrefix)
                .findings(findings)
                .elevatedConcern(elevatedConcern)
                .summary(summary)
                .build();
    }

    private ReferralAnomalyFindingEntity evaluateRule(
            ReferralAnomalyRuleEntity rule,
            String subjectId,
            String subjectType,
            Long companyId,
            String activityType,
            ContextClassification classification,
            DeviceCategory deviceCategory,
            String browserFamily,
            String networkHmac,
            String clientIdHmac,
            LocalDateTime windowStart,
            String correlationId,
            LocalDateTime now
    ) {
        switch (rule.getAnomalyCategory()) {
            case DEVICE_CONTEXT_CHANGE -> {
                if (classification == ContextClassification.CHANGED_CONTEXT) {
                    return buildFinding(rule, subjectId, subjectType, companyId,
                            "Device Context Shift Detected",
                            "Technical context shifted (browser/device category) from established baseline during " + activityType + ".",
                            "{\"classification\":\"CHANGED_CONTEXT\",\"browser\":\"" + browserFamily + "\",\"device\":\"" + deviceCategory + "\"}",
                            correlationId, now);
                }
            }
            case SHARED_DEVICE_CONTEXT -> {
                if (clientIdHmac != null) {
                    long sharedCount = observationRepository.countDistinctSubjectsByClientIdHmacSince(clientIdHmac, windowStart);
                    if (sharedCount >= rule.getThresholdValue()) {
                        return buildFinding(rule, subjectId, subjectType, companyId,
                                "Shared Device Context Across Accounts",
                                "Observed " + sharedCount + " distinct accounts sharing an identical purpose-limited client context.",
                                "{\"shared_accounts_count\":" + sharedCount + ",\"threshold\":" + rule.getThresholdValue() + "}",
                                correlationId, now);
                    }
                }
            }
            case NETWORK_CONTEXT_REUSE -> {
                long reuseCount = observationRepository.countDistinctSubjectsByNetworkHmacSince(networkHmac, windowStart);
                if (reuseCount >= rule.getThresholdValue()) {
                    return buildFinding(rule, subjectId, subjectType, companyId,
                            "Concentrated Network Context Reuse",
                            "Observed " + reuseCount + " distinct accounts operating from the same network context within observation window.",
                            "{\"distinct_subjects_count\":" + reuseCount + ",\"threshold\":" + rule.getThresholdValue() + "}",
                            correlationId, now);
                }
            }
            case NETWORK_CONTEXT_CHANGE -> {
                List<String> prefixes = observationRepository.findDistinctNetworkPrefixesForSubjectSince(subjectId, windowStart);
                if (prefixes.size() >= rule.getThresholdValue()) {
                    return buildFinding(rule, subjectId, subjectType, companyId,
                            "Rapid Network Context Switching",
                            "Subject switched across " + prefixes.size() + " disjoint network prefixes within observation window.",
                            "{\"distinct_prefixes_count\":" + prefixes.size() + ",\"threshold\":" + rule.getThresholdValue() + "}",
                            correlationId, now);
                }
            }
            default -> {
                // Other rules handled or evaluated statically
            }
        }
        return null;
    }

    private ReferralAnomalyFindingEntity buildFinding(
            ReferralAnomalyRuleEntity rule,
            String subjectId,
            String subjectType,
            Long companyId,
            String title,
            String explanation,
            String evidenceSummary,
            String correlationId,
            LocalDateTime now
    ) {
        return ReferralAnomalyFindingEntity.builder()
                .findingReference("ANM-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                .companyId(companyId)
                .subjectType(subjectType)
                .subjectId(subjectId)
                .ruleCode(rule.getRuleCode())
                .ruleVersion(rule.getRuleVersion())
                .anomalyCategory(rule.getAnomalyCategory())
                .severity(rule.getSeverity())
                .title(title)
                .explanation(explanation)
                .evidenceSummary(evidenceSummary)
                .dataSufficiency(DataSufficiency.COMPLETE)
                .observationWindowSeconds(rule.getWindowSeconds())
                .correlationId(correlationId)
                .detectedAt(now)
                .reviewed(false)
                .build();
    }

    private List<ReferralAnomalyRuleEntity> getDefaultFallbackRules(String activityType) {
        return List.of(
                ReferralAnomalyRuleEntity.builder()
                        .ruleCode("FALLBACK_SHARED_DEVICE")
                        .ruleName("Shared Device Context")
                        .anomalyCategory(AnomalyCategory.SHARED_DEVICE_CONTEXT)
                        .severity(AnomalySeverity.HIGH)
                        .thresholdValue(3.0)
                        .windowSeconds(86400)
                        .ruleVersion(1)
                        .enabled(true)
                        .build(),
                ReferralAnomalyRuleEntity.builder()
                        .ruleCode("FALLBACK_NETWORK_REUSE")
                        .ruleName("Network Context Reuse")
                        .anomalyCategory(AnomalyCategory.NETWORK_CONTEXT_REUSE)
                        .severity(AnomalySeverity.MEDIUM)
                        .thresholdValue(5.0)
                        .windowSeconds(86400)
                        .ruleVersion(1)
                        .enabled(true)
                        .build(),
                ReferralAnomalyRuleEntity.builder()
                        .ruleCode("FALLBACK_NETWORK_HOPPING")
                        .ruleName("Network Context Hopping")
                        .anomalyCategory(AnomalyCategory.NETWORK_CONTEXT_CHANGE)
                        .severity(AnomalySeverity.MEDIUM)
                        .thresholdValue(3.0)
                        .windowSeconds(1800)
                        .ruleVersion(1)
                        .enabled(true)
                        .build()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralAnomalyRuleDto> getRules(AnomalyCategory category, Boolean enabled, Pageable pageable) {
        return ruleRepository.searchRules(category, enabled, pageable)
                .map(this::toRuleDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAnomalyRuleDto getRuleById(Long id) {
        ReferralAnomalyRuleEntity entity = ruleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anomaly rule not found with ID: " + id));
        return toRuleDto(entity);
    }

    @Override
    @Transactional
    public ReferralAnomalyRuleDto createRule(CreateAnomalyRuleRequest request) {
        if (ruleRepository.findByRuleCode(request.getRuleCode()).isPresent()) {
            throw new IllegalArgumentException("An anomaly rule with code '" + request.getRuleCode() + "' already exists");
        }

        ReferralAnomalyRuleEntity entity = ReferralAnomalyRuleEntity.builder()
                .ruleCode(request.getRuleCode().trim().toUpperCase())
                .ruleName(request.getRuleName().trim())
                .description(request.getDescription())
                .anomalyCategory(request.getAnomalyCategory())
                .severity(request.getSeverity() != null ? request.getSeverity() : AnomalySeverity.MEDIUM)
                .applicableActivity(request.getApplicableActivity() != null ? request.getApplicableActivity() : "ALL")
                .windowSeconds(request.getWindowSeconds() != null ? request.getWindowSeconds() : 3600)
                .thresholdValue(request.getThresholdValue() != null ? request.getThresholdValue() : 1.0)
                .minObservationCount(request.getMinObservationCount() != null ? request.getMinObservationCount() : 1)
                .ruleVersion(1)
                .enabled(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return toRuleDto(ruleRepository.save(entity));
    }

    @Override
    @Transactional
    public ReferralAnomalyRuleDto updateRule(Long id, UpdateAnomalyRuleRequest request) {
        ReferralAnomalyRuleEntity entity = ruleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anomaly rule not found with ID: " + id));

        if (request.getRuleName() != null && !request.getRuleName().isBlank()) {
            entity.setRuleName(request.getRuleName().trim());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription().trim());
        }
        if (request.getSeverity() != null) {
            entity.setSeverity(request.getSeverity());
        }
        if (request.getApplicableActivity() != null) {
            entity.setApplicableActivity(request.getApplicableActivity());
        }
        if (request.getWindowSeconds() != null) {
            entity.setWindowSeconds(request.getWindowSeconds());
        }
        if (request.getThresholdValue() != null) {
            entity.setThresholdValue(request.getThresholdValue());
        }
        if (request.getMinObservationCount() != null) {
            entity.setMinObservationCount(request.getMinObservationCount());
        }
        if (request.getEnabled() != null) {
            entity.setEnabled(request.getEnabled());
        }
        entity.setRuleVersion(entity.getRuleVersion() + 1);
        entity.setUpdatedAt(LocalDateTime.now());

        return toRuleDto(ruleRepository.save(entity));
    }

    @Override
    @Transactional
    public ReferralAnomalyRuleDto toggleRuleStatus(Long id, boolean enabled) {
        ReferralAnomalyRuleEntity entity = ruleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anomaly rule not found with ID: " + id));
        entity.setEnabled(enabled);
        entity.setUpdatedAt(LocalDateTime.now());
        return toRuleDto(ruleRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralAnomalyFindingDto> getFindings(
            Long companyId,
            AnomalyCategory category,
            AnomalySeverity severity,
            String subjectId,
            Pageable pageable
    ) {
        return findingRepository.searchFindings(companyId, category, severity, subjectId, pageable)
                .map(this::toFindingDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAnomalyFindingDto getFindingById(Long id) {
        ReferralAnomalyFindingEntity entity = findingRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anomaly finding not found with ID: " + id));
        return toFindingDto(entity);
    }

    @Override
    @Transactional
    public void markFindingReviewed(Long id) {
        ReferralAnomalyFindingEntity entity = findingRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anomaly finding not found with ID: " + id));
        entity.setReviewed(true);
        findingRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralContextObservationDto> getObservations(Long companyId, String subjectId, Pageable pageable) {
        return observationRepository.searchObservations(companyId, subjectId, pageable)
                .map(this::toObservationDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAnomalyMetricsDto getMetrics(Long companyId) {
        long totalFindings = findingRepository.count();
        long recentFindings = findingRepository.countFindingsSince(LocalDateTime.now().minusHours(24));
        long totalObservations = observationRepository.count();

        Map<String, Long> byCategory = new HashMap<>();
        for (AnomalyCategory cat : AnomalyCategory.values()) {
            byCategory.put(cat.name(), findingRepository.countByAnomalyCategory(cat));
        }

        Map<String, Long> bySeverity = new HashMap<>();
        for (AnomalySeverity sev : AnomalySeverity.values()) {
            bySeverity.put(sev.name(), findingRepository.countBySeverity(sev));
        }

        return ReferralAnomalyMetricsDto.builder()
                .totalFindings(totalFindings)
                .recentFindings(recentFindings)
                .totalObservations(totalObservations)
                .findingsByCategory(byCategory)
                .findingsBySeverity(bySeverity)
                .build();
    }

    @Override
    @Transactional
    @Scheduled(cron = "${app.security.anomaly.retention-cron:0 0 3 * * ?}") // 3 AM daily
    public int purgeExpiredObservations() {
        int deleted = observationRepository.deleteExpiredObservations(LocalDateTime.now());
        if (deleted > 0) {
            log.info("Purged {} expired referral context observations under data retention policy", deleted);
        }
        return deleted;
    }

    private ReferralAnomalyRuleDto toRuleDto(ReferralAnomalyRuleEntity entity) {
        return ReferralAnomalyRuleDto.builder()
                .id(entity.getId())
                .ruleCode(entity.getRuleCode())
                .ruleName(entity.getRuleName())
                .description(entity.getDescription())
                .anomalyCategory(entity.getAnomalyCategory())
                .severity(entity.getSeverity())
                .applicableActivity(entity.getApplicableActivity())
                .windowSeconds(entity.getWindowSeconds())
                .thresholdValue(entity.getThresholdValue())
                .minObservationCount(entity.getMinObservationCount())
                .ruleVersion(entity.getRuleVersion())
                .enabled(entity.getEnabled())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReferralAnomalyFindingDto toFindingDto(ReferralAnomalyFindingEntity entity) {
        return ReferralAnomalyFindingDto.builder()
                .id(entity.getId())
                .findingReference(entity.getFindingReference())
                .companyId(entity.getCompanyId())
                .subjectType(entity.getSubjectType())
                .subjectId(entity.getSubjectId())
                .ruleCode(entity.getRuleCode())
                .ruleVersion(entity.getRuleVersion())
                .anomalyCategory(entity.getAnomalyCategory())
                .severity(entity.getSeverity())
                .title(entity.getTitle())
                .explanation(entity.getExplanation())
                .evidenceSummary(entity.getEvidenceSummary())
                .dataSufficiency(entity.getDataSufficiency())
                .observationWindowSeconds(entity.getObservationWindowSeconds())
                .correlationId(entity.getCorrelationId())
                .detectedAt(entity.getDetectedAt())
                .reviewed(entity.getReviewed())
                .build();
    }

    private ReferralContextObservationDto toObservationDto(ReferralContextObservationEntity entity) {
        return ReferralContextObservationDto.builder()
                .id(entity.getId())
                .observationReference(entity.getObservationReference())
                .companyId(entity.getCompanyId())
                .subjectType(entity.getSubjectType())
                .subjectId(entity.getSubjectId())
                .browserFamily(entity.getBrowserFamily())
                .osFamily(entity.getOsFamily())
                .deviceCategory(entity.getDeviceCategory())
                .networkPrefix(entity.getNetworkPrefix())
                .contextClassification(entity.getContextClassification())
                .activityType(entity.getActivityType())
                .observedAt(entity.getObservedAt())
                .build();
    }
}

