package com.hyrrapp.common.slo.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.slo.dto.*;
import com.hyrrapp.common.slo.entity.*;
import com.hyrrapp.common.slo.repository.*;
import com.hyrrapp.common.slo.service.SloReliabilityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SloReliabilityServiceImpl implements SloReliabilityService {

    private final SliDefinitionRepository sliRepository;
    private final SloDefinitionRepository sloRepository;
    private final SloEvaluationRepository evaluationRepository;
    private final SloAlertRuleRepository ruleRepository;
    private final SloAlertRepository alertRepository;
    private final SloAuditLedgerRepository ledgerRepository;
    private final ObjectMapper objectMapper;

    private static final String CATALOG_RESOURCE = "architecture/slo-error-budgets-intelligent-alerting-catalog.json";

    @Override
    public SloCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, SloCatalogDto.class);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to load SLO catalog from classpath, falling back: {}", ex.getMessage());
        }
        return SloCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(28)
                .module(Map.of("code", "MODULE-132", "name", "Service-Level Objectives, Error Budgets & Intelligent Alerting"))
                .governance(Map.of("reliabilityFramework", "Google SRE Multi-Window Multi-Burn-Rate Model"))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SloSummaryDto getSummary() {
        List<SliDefinitionEntity> allSlis = sliRepository.findAll();
        List<SloDefinitionEntity> allSlos = sloRepository.findAll();
        List<SloAlertEntity> allAlerts = alertRepository.findAll();
        List<SloEvaluationEntity> allEvals = evaluationRepository.findAll();

        long approvedCount = allSlos.stream().filter(s -> "APPROVED".equalsIgnoreCase(s.getApprovalStatus())).count();
        long provisionalCount = allSlos.stream().filter(s -> "PROVISIONAL".equalsIgnoreCase(s.getApprovalStatus())).count();

        // Calculate state counts from latest evaluations
        Map<String, SloEvaluationEntity> latestEvalBySlo = new HashMap<>();
        for (SloEvaluationEntity eval : allEvals) {
            latestEvalBySlo.putIfAbsent(eval.getSloId(), eval);
        }

        long healthyCount = 0;
        long atRiskCount = 0;
        long exhaustedCount = 0;
        double sumRemaining = 0.0;
        int evaluatedCount = 0;

        for (SloEvaluationEntity eval : latestEvalBySlo.values()) {
            evaluatedCount++;
            sumRemaining += eval.getRemainingBudgetPercentage().doubleValue();
            if ("HEALTHY".equalsIgnoreCase(eval.getReliabilityState())) {
                healthyCount++;
            } else if ("AT_RISK".equalsIgnoreCase(eval.getReliabilityState())) {
                atRiskCount++;
            } else if ("BUDGET_EXHAUSTED".equalsIgnoreCase(eval.getReliabilityState())) {
                exhaustedCount++;
            }
        }

        BigDecimal avgRemaining = evaluatedCount > 0
                ? BigDecimal.valueOf(sumRemaining / evaluatedCount).setScale(2, RoundingMode.HALF_UP)
                : new BigDecimal("100.00");

        long activeAlerts = allAlerts.stream().filter(a -> "FIRING".equalsIgnoreCase(a.getState()) || "ACKNOWLEDGED".equalsIgnoreCase(a.getState())).count();
        long criticalAlerts = allAlerts.stream().filter(a -> "CRITICAL".equalsIgnoreCase(a.getSeverity()) && !"RESOLVED".equalsIgnoreCase(a.getState())).count();
        long highAlerts = allAlerts.stream().filter(a -> "HIGH".equalsIgnoreCase(a.getSeverity()) && !"RESOLVED".equalsIgnoreCase(a.getState())).count();

        Map<String, Long> slosByCriticality = allSlos.stream()
                .collect(Collectors.groupingBy(SloDefinitionEntity::getCriticality, Collectors.counting()));

        Map<String, Long> alertsBySeverity = allAlerts.stream()
                .collect(Collectors.groupingBy(SloAlertEntity::getSeverity, Collectors.counting()));

        return SloSummaryDto.builder()
                .averageErrorBudgetRemainingPercentage(avgRemaining)
                .totalSlisCount((long) allSlis.size())
                .totalSlosCount((long) allSlos.size())
                .approvedSlosCount(approvedCount)
                .provisionalSlosCount(provisionalCount)
                .healthySlosCount(healthyCount)
                .atRiskSlosCount(atRiskCount)
                .budgetExhaustedSlosCount(exhaustedCount)
                .activeAlertsCount(activeAlerts)
                .criticalAlertsCount(criticalAlerts)
                .highAlertsCount(highAlerts)
                .slosByCriticality(slosByCriticality)
                .alertsBySeverity(alertsBySeverity)
                .governanceStandard("Google SRE Multi-Window Multi-Burn-Rate Model")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SliDefinitionDto> listSlis(String workflow, String measurementType) {
        return sliRepository.findAll().stream()
                .filter(s -> workflow == null || workflow.isBlank() || workflow.equalsIgnoreCase(s.getWorkflow()))
                .filter(s -> measurementType == null || measurementType.isBlank() || measurementType.equalsIgnoreCase(s.getMeasurementType()))
                .map(this::mapSliToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SliDefinitionDto getSliById(String sliId) {
        return sliRepository.findBySliId(sliId)
                .map(this::mapSliToDto)
                .orElseThrow(() -> new IllegalArgumentException("SLI definition not found: " + sliId));
    }

    @Override
    @Transactional
    public SliDefinitionDto createSli(CreateSliRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        String sliId = "SLI-" + request.getWorkflow().toUpperCase().replace("_", "-") + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        SliDefinitionEntity entity = SliDefinitionEntity.builder()
                .sliId(sliId)
                .name(request.getName())
                .workflow(request.getWorkflow().toUpperCase())
                .measurementType(request.getMeasurementType() != null ? request.getMeasurementType() : "AVAILABILITY")
                .numeratorSource(request.getNumeratorSource())
                .denominatorSource(request.getDenominatorSource())
                .successCriteria(request.getSuccessCriteria())
                .targetUnit(request.getTargetUnit() != null ? request.getTargetUnit() : "PERCENTAGE")
                .aggregationIntervalSeconds(request.getAggregationIntervalSeconds() != null ? request.getAggregationIntervalSeconds() : 300)
                .ownerTeam(request.getOwnerTeam() != null ? request.getOwnerTeam() : "SRE_PLATFORM")
                .isActive(true)
                .provenance("USER_CUSTOM")
                .createdAt(Instant.now())
                .build();

        SliDefinitionEntity saved = sliRepository.save(entity);
        recordLedger(sliId, "SLI_CREATED", null, "ACTIVE", actor, actorRole,
                String.format("{\"workflow\":\"%s\",\"type\":\"%s\"}", request.getWorkflow(), request.getMeasurementType()));

        log.info("SLI [{}] created for workflow [{}] by [{}]", sliId, request.getWorkflow(), actor);
        return mapSliToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SloDefinitionDto> listSlos(String approvalStatus, String criticality, String status) {
        return sloRepository.findAllByOrderByCriticalityAscNameAsc().stream()
                .filter(s -> approvalStatus == null || approvalStatus.isBlank() || approvalStatus.equalsIgnoreCase(s.getApprovalStatus()))
                .filter(s -> criticality == null || criticality.isBlank() || criticality.equalsIgnoreCase(s.getCriticality()))
                .filter(s -> status == null || status.isBlank() || status.equalsIgnoreCase(s.getStatus()))
                .map(this::mapSloToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SloDefinitionDto getSloById(String sloId) {
        return sloRepository.findBySloId(sloId)
                .map(this::mapSloToDto)
                .orElseThrow(() -> new IllegalArgumentException("SLO definition not found: " + sloId));
    }

    @Override
    @Transactional
    public SloDefinitionDto createSlo(CreateSloRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        if (request.getTargetPercentage() == null ||
            request.getTargetPercentage().compareTo(BigDecimal.valueOf(0.01)) < 0 ||
            request.getTargetPercentage().compareTo(BigDecimal.valueOf(100.00)) > 0) {
            throw new IllegalArgumentException("Target percentage must be between 0.01 and 100.00");
        }

        if (!sliRepository.findBySliId(request.getSliId()).isPresent()) {
            throw new IllegalArgumentException("Associated SLI not found: " + request.getSliId());
        }

        String sloId = "SLO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SloDefinitionEntity entity = SloDefinitionEntity.builder()
                .sloId(sloId)
                .name(request.getName())
                .description(request.getDescription())
                .sliId(request.getSliId())
                .targetPercentage(request.getTargetPercentage())
                .latencyThresholdMs(request.getLatencyThresholdMs())
                .measurementWindowDays(request.getMeasurementWindowDays() != null ? request.getMeasurementWindowDays() : 30)
                .evaluationFrequencySeconds(request.getEvaluationFrequencySeconds() != null ? request.getEvaluationFrequencySeconds() : 60)
                .criticality(request.getCriticality() != null ? request.getCriticality() : "TIER_1_CORE")
                .approvalStatus("PROVISIONAL") // Invariant INV-SLO-02: New SLOs start PROVISIONAL
                .status("ACTIVE")
                .version(1)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        SloDefinitionEntity saved = sloRepository.save(entity);
        recordLedger(sloId, "SLO_CREATED", null, "PROVISIONAL", actor, actorRole,
                String.format("{\"target\":%s,\"windowDays\":%d}", request.getTargetPercentage(), request.getMeasurementWindowDays()));

        log.info("SLO [{}] created in PROVISIONAL state by [{}]", sloId, actor);
        return mapSloToDto(saved);
    }

    @Override
    @Transactional
    public SloDefinitionDto approveSlo(String sloId, ApproveSloRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SloDefinitionEntity slo = sloRepository.findBySloId(sloId)
                .orElseThrow(() -> new IllegalArgumentException("SLO definition not found: " + sloId));

        String prevState = slo.getApprovalStatus();
        String newApproval = "REJECTED".equalsIgnoreCase(request.getApprovalStatus()) ? "REJECTED" : "APPROVED";

        slo.setApprovalStatus(newApproval);
        slo.setApprover(actor);
        slo.setApprovedAt(Instant.now());
        slo.setUpdatedAt(Instant.now());

        SloDefinitionEntity saved = sloRepository.save(slo);
        recordLedger(sloId, "SLO_APPROVAL_UPDATED", prevState, newApproval, actor, actorRole,
                String.format("{\"rationale\":\"%s\"}", request.getRationale() != null ? request.getRationale() : "Formal approval"));

        log.info("SLO [{}] transitioned from [{}] to [{}] by [{}]", sloId, prevState, newApproval, actor);
        return mapSloToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SloEvaluationDto> listEvaluations(String sloId, String reliabilityState) {
        List<SloEvaluationEntity> evals = sloId != null && !sloId.isBlank()
                ? evaluationRepository.findBySloIdOrderByEvaluatedAtDesc(sloId)
                : evaluationRepository.findAllByOrderByEvaluatedAtDesc();

        return evals.stream()
                .filter(e -> reliabilityState == null || reliabilityState.isBlank() || reliabilityState.equalsIgnoreCase(e.getReliabilityState()))
                .map(this::mapEvaluationToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SloEvaluationDto evaluateSlo(EvaluateSloRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SloDefinitionEntity slo = sloRepository.findBySloId(request.getSloId())
                .orElseThrow(() -> new IllegalArgumentException("SLO definition not found: " + request.getSloId()));

        long eligibleEvents = request.getSimulatedEligibleEvents() != null ? request.getSimulatedEligibleEvents() : 10000L;
        long badEvents = request.getSimulatedBadEvents() != null ? request.getSimulatedBadEvents() : 2L;
        long successfulEvents = Math.max(0, eligibleEvents - badEvents);

        BigDecimal targetPercentage = slo.getTargetPercentage();
        BigDecimal errorBudgetPercentage = BigDecimal.valueOf(100.0).subtract(targetPercentage); // 100% - Target%

        // Invariant INV-SLO-03: Safe calculations for zero denominators or insufficient data
        String reliabilityState;
        BigDecimal observedSli;
        BigDecimal budgetConsumed;
        BigDecimal remainingBudget;
        BigDecimal burnRate;
        long allowedBadEvents;

        if (eligibleEvents == 0) {
            reliabilityState = "INSUFFICIENT_DATA";
            observedSli = BigDecimal.valueOf(100.0);
            budgetConsumed = BigDecimal.ZERO;
            remainingBudget = BigDecimal.valueOf(100.0);
            burnRate = BigDecimal.ZERO;
            allowedBadEvents = 0L;
        } else {
            observedSli = BigDecimal.valueOf(((double) successfulEvents / eligibleEvents) * 100.0)
                    .setScale(3, RoundingMode.HALF_UP);

            // Allowed bad events = eligible * (errorBudget / 100)
            double allowedExact = eligibleEvents * (errorBudgetPercentage.doubleValue() / 100.0);
            allowedBadEvents = Math.max(1L, Math.round(allowedExact));

            // Budget consumed % = (badEvents / allowedBadEvents) * 100
            double consumedExact = ((double) badEvents / allowedBadEvents) * 100.0;
            budgetConsumed = BigDecimal.valueOf(consumedExact).setScale(2, RoundingMode.HALF_UP);
            remainingBudget = BigDecimal.valueOf(Math.max(0.0, 100.0 - consumedExact)).setScale(2, RoundingMode.HALF_UP);

            // Burn rate = (observed error rate) / (error budget percentage / 100)
            double observedErrorRate = (double) badEvents / eligibleEvents;
            double budgetErrorRate = Math.max(0.00001, errorBudgetPercentage.doubleValue() / 100.0);
            burnRate = BigDecimal.valueOf(observedErrorRate / budgetErrorRate).setScale(2, RoundingMode.HALF_UP);

            // State classification
            if (eligibleEvents < 50 && badEvents == 0) {
                reliabilityState = "INSUFFICIENT_DATA";
            } else if (budgetConsumed.compareTo(BigDecimal.valueOf(100.0)) >= 0) {
                reliabilityState = "BUDGET_EXHAUSTED";
            } else if (budgetConsumed.compareTo(BigDecimal.valueOf(70.0)) >= 0) {
                reliabilityState = "AT_RISK";
            } else {
                reliabilityState = "HEALTHY";
            }
        }

        String evalId = "EVAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String checksumInput = evalId + ":" + slo.getSloId() + ":" + observedSli + ":" + budgetConsumed + ":" + Instant.now();
        String sha256 = calculateSha256(checksumInput);

        SloEvaluationEntity entity = SloEvaluationEntity.builder()
                .evaluationId(evalId)
                .sloId(slo.getSloId())
                .evaluationWindowMinutes(request.getWindowMinutes() != null ? request.getWindowMinutes() : 60)
                .totalEligibleEvents(eligibleEvents)
                .successfulEvents(successfulEvents)
                .badEvents(badEvents)
                .observedSliPercentage(observedSli)
                .targetSloPercentage(targetPercentage)
                .allowedBadEvents(allowedBadEvents)
                .budgetConsumedPercentage(budgetConsumed)
                .remainingBudgetPercentage(remainingBudget)
                .burnRate(burnRate)
                .reliabilityState(reliabilityState)
                .evidenceChecksumSha256(sha256)
                .evaluatedAt(Instant.now())
                .build();

        SloEvaluationEntity saved = evaluationRepository.save(entity);

        recordLedger(evalId, "SLO_EVALUATION_COMPLETED", null, reliabilityState, actor, actorRole,
                String.format("{\"sloId\":\"%s\",\"consumed\":%s,\"remaining\":%s,\"burnRate\":%s}",
                        slo.getSloId(), budgetConsumed, remainingBudget, burnRate));

        // Intelligent Alert & Deduplication Engine (INV-SLO-04, INV-SLO-05, INV-SLO-06)
        processAlertRulesForEvaluation(slo, saved, burnRate, budgetConsumed, reliabilityState, actor, actorRole);

        log.info("SLO [{}] evaluated: SLI [{}]%, Consumed [{}]%, Remaining [{}]%, State [{}]",
                slo.getSloId(), observedSli, budgetConsumed, remainingBudget, reliabilityState);

        return mapEvaluationToDto(saved);
    }

    private void processAlertRulesForEvaluation(SloDefinitionEntity slo, SloEvaluationEntity eval,
                                               BigDecimal burnRate, BigDecimal budgetConsumed,
                                               String state, String actor, String actorRole) {
        List<SloAlertRuleEntity> rules = ruleRepository.findBySloId(slo.getSloId());

        for (SloAlertRuleEntity rule : rules) {
            if (!rule.getIsEnabled()) continue;

            boolean triggered = false;
            String triggerReason = "";

            if ("BUDGET_EXHAUSTED".equalsIgnoreCase(rule.getAlertType()) && "BUDGET_EXHAUSTED".equalsIgnoreCase(state)) {
                triggered = true;
                triggerReason = String.format("SLO Error Budget Exhausted (Consumed %s%%)", budgetConsumed);
            } else if ("ERROR_BUDGET_FAST_BURN".equalsIgnoreCase(rule.getAlertType()) && burnRate.compareTo(rule.getBurnRateThreshold()) >= 0) {
                triggered = true;
                triggerReason = String.format("Fast Error Budget Burn Rate Exceeded (Observed %sx vs Threshold %sx)", burnRate, rule.getBurnRateThreshold());
            } else if ("ERROR_BUDGET_SLOW_BURN".equalsIgnoreCase(rule.getAlertType()) && burnRate.compareTo(rule.getBurnRateThreshold()) >= 0) {
                triggered = true;
                triggerReason = String.format("Slow Error Budget Burn Rate Exceeded (Observed %sx vs Threshold %sx)", burnRate, rule.getBurnRateThreshold());
            }

            String component = slo.getName().replaceAll("\\s+", "");
            // Invariant INV-SLO-05: Deterministic deduplication fingerprint
            String dedupFingerprint = calculateSha256(rule.getRuleId() + ":" + slo.getSloId() + ":" + component);

            if (triggered) {
                // Check if active firing alert exists with same fingerprint within cooldown
                Optional<SloAlertEntity> existingAlert = alertRepository.findByDedupFingerprintAndState(dedupFingerprint, "FIRING");

                if (existingAlert.isPresent()) {
                    SloAlertEntity alert = existingAlert.get();
                    alert.setOccurrenceCount(alert.getOccurrenceCount() + 1);
                    alert.setObservedValue(burnRate);
                    alertRepository.save(alert);
                    log.info("Duplicate alert suppressed for fingerprint [{}] (occurrences: {})", dedupFingerprint, alert.getOccurrenceCount());
                } else {
                    String alertId = "ALT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                    SloAlertEntity newAlert = SloAlertEntity.builder()
                            .alertId(alertId)
                            .ruleId(rule.getRuleId())
                            .sloId(slo.getSloId())
                            .title(rule.getName() + " - " + slo.getName())
                            .description(triggerReason + ". Investigation runbook: " + (rule.getRunbookUrl() != null ? rule.getRunbookUrl() : "None"))
                            .severity(rule.getSeverity())
                            .componentName(component)
                            .state("FIRING")
                            .dedupFingerprint(dedupFingerprint)
                            .observedValue(burnRate)
                            .thresholdValue(rule.getBurnRateThreshold())
                            .occurrenceCount(1)
                            .firedAt(Instant.now())
                            .evidenceChecksumSha256(eval.getEvidenceChecksumSha256())
                            .build();

                    alertRepository.save(newAlert);
                    recordLedger(alertId, "ALERT_FIRED", null, "FIRING", actor, actorRole,
                            String.format("{\"ruleId\":\"%s\",\"severity\":\"%s\"}", rule.getRuleId(), rule.getSeverity()));

                    log.warn("Operational Alert [{}] FIRED for SLO [{}]: {}", alertId, slo.getSloId(), triggerReason);
                }
            } else if ("HEALTHY".equalsIgnoreCase(state)) {
                // Invariant INV-SLO-06: Auto-recovery when healthy
                Optional<SloAlertEntity> firingAlert = alertRepository.findByDedupFingerprintAndState(dedupFingerprint, "FIRING");
                if (firingAlert.isPresent()) {
                    SloAlertEntity alert = firingAlert.get();
                    alert.setState("RESOLVED");
                    alert.setResolvedAt(Instant.now());
                    alert.setResolvedBy("system-auto-recovery");
                    alertRepository.save(alert);

                    recordLedger(alert.getAlertId(), "ALERT_AUTO_RESOLVED", "FIRING", "RESOLVED", "system-auto-recovery", "ROLE_SYSTEM",
                            "{\"reason\":\"SLI returned to healthy threshold\"}");

                    log.info("Alert [{}] AUTO-RESOLVED as SLI recovered to healthy state", alert.getAlertId());
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SloAlertRuleDto> listAlertRules(String sloId, String severity) {
        return ruleRepository.findAll().stream()
                .filter(r -> sloId == null || sloId.isBlank() || sloId.equalsIgnoreCase(r.getSloId()))
                .filter(r -> severity == null || severity.isBlank() || severity.equalsIgnoreCase(r.getSeverity()))
                .map(this::mapRuleToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SloAlertDto> listAlerts(String state, String severity, String sloId) {
        return alertRepository.findAllByOrderByFiredAtDesc().stream()
                .filter(a -> state == null || state.isBlank() || state.equalsIgnoreCase(a.getState()))
                .filter(a -> severity == null || severity.isBlank() || severity.equalsIgnoreCase(a.getSeverity()))
                .filter(a -> sloId == null || sloId.isBlank() || sloId.equalsIgnoreCase(a.getSloId()))
                .map(this::mapAlertToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SloAlertDto getAlertById(String alertId) {
        return alertRepository.findByAlertId(alertId)
                .map(this::mapAlertToDto)
                .orElseThrow(() -> new IllegalArgumentException("Alert not found: " + alertId));
    }

    @Override
    @Transactional
    public SloAlertDto acknowledgeAlert(String alertId, AcknowledgeAlertRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SloAlertEntity alert = alertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new IllegalArgumentException("Alert not found: " + alertId));

        String prevState = alert.getState();
        alert.setState("ACKNOWLEDGED");
        alert.setAcknowledgedBy(actor);
        alert.setAcknowledgedAt(Instant.now());
        alert.setAcknowledgmentNotes(request != null ? request.getNotes() : null);

        SloAlertEntity saved = alertRepository.save(alert);
        recordLedger(alertId, "ALERT_ACKNOWLEDGED", prevState, "ACKNOWLEDGED", actor, actorRole,
                String.format("{\"notes\":\"%s\"}", request != null ? request.getNotes() : ""));

        log.info("Alert [{}] acknowledged by [{}]", alertId, actor);
        return mapAlertToDto(saved);
    }

    @Override
    @Transactional
    public SloAlertDto resolveAlert(String alertId, ResolveAlertRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SloAlertEntity alert = alertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new IllegalArgumentException("Alert not found: " + alertId));

        String prevState = alert.getState();
        alert.setState("RESOLVED");
        alert.setResolvedBy(actor);
        alert.setResolvedAt(Instant.now());

        SloAlertEntity saved = alertRepository.save(alert);
        recordLedger(alertId, "ALERT_RESOLVED", prevState, "RESOLVED", actor, actorRole,
                String.format("{\"notes\":\"%s\"}", request != null ? request.getResolutionNotes() : ""));

        log.info("Alert [{}] resolved by [{}]", alertId, actor);
        return mapAlertToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SloAuditLedgerDto> getAuditLedger() {
        return ledgerRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::mapLedgerToDto)
                .collect(Collectors.toList());
    }

    // Helper: Enforce Auditor Zero-Mutation Guard (INV-SLO-08)
    private void assertNonAuditorRole(String actorRole) {
        if (actorRole != null && (actorRole.contains("ROLE_SUPPORT_AUDITOR") || actorRole.contains("ROLE_SUPPORT_QUALITY_AUDITOR"))) {
            log.warn("Auditor Zero-Mutation Guard: Mutation rejected for audit role [{}]", actorRole);
            throw new SecurityException("Auditor Zero-Mutation Guard: Mutation operations prohibited for audit roles");
        }
    }

    // Helper: Cryptographic SHA-256 calculation
    private String calculateSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm unavailable", e);
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    // Helper: Ledger record creation
    private void recordLedger(String entityId, String action, String prevState, String newState,
                             String actor, String actorRole, String metadataJson) {
        String eventId = "LEDGER-SLO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String checksumInput = eventId + ":" + entityId + ":" + action + ":" + newState + ":" + Instant.now();
        String checksum = calculateSha256(checksumInput);

        SloAuditLedgerEntity ledger = SloAuditLedgerEntity.builder()
                .eventId(eventId)
                .entityId(entityId)
                .action(action)
                .previousState(prevState)
                .newState(newState)
                .actor(actor != null ? actor : "system")
                .actorRole(actorRole != null ? actorRole : "ROLE_SYSTEM")
                .sha256Checksum(checksum)
                .metadataJson(metadataJson)
                .createdAt(Instant.now())
                .build();

        ledgerRepository.save(ledger);
    }

    // Mappers
    private SliDefinitionDto mapSliToDto(SliDefinitionEntity e) {
        return SliDefinitionDto.builder()
                .id(e.getId())
                .sliId(e.getSliId())
                .name(e.getName())
                .workflow(e.getWorkflow())
                .measurementType(e.getMeasurementType())
                .numeratorSource(e.getNumeratorSource())
                .denominatorSource(e.getDenominatorSource())
                .successCriteria(e.getSuccessCriteria())
                .targetUnit(e.getTargetUnit())
                .aggregationIntervalSeconds(e.getAggregationIntervalSeconds())
                .ownerTeam(e.getOwnerTeam())
                .isActive(e.getIsActive())
                .provenance(e.getProvenance())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private SloDefinitionDto mapSloToDto(SloDefinitionEntity e) {
        return SloDefinitionDto.builder()
                .id(e.getId())
                .sloId(e.getSloId())
                .name(e.getName())
                .description(e.getDescription())
                .sliId(e.getSliId())
                .targetPercentage(e.getTargetPercentage())
                .latencyThresholdMs(e.getLatencyThresholdMs())
                .measurementWindowDays(e.getMeasurementWindowDays())
                .evaluationFrequencySeconds(e.getEvaluationFrequencySeconds())
                .criticality(e.getCriticality())
                .approvalStatus(e.getApprovalStatus())
                .approver(e.getApprover())
                .approvedAt(e.getApprovedAt())
                .status(e.getStatus())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private SloEvaluationDto mapEvaluationToDto(SloEvaluationEntity e) {
        return SloEvaluationDto.builder()
                .id(e.getId())
                .evaluationId(e.getEvaluationId())
                .sloId(e.getSloId())
                .evaluationWindowMinutes(e.getEvaluationWindowMinutes())
                .totalEligibleEvents(e.getTotalEligibleEvents())
                .successfulEvents(e.getSuccessfulEvents())
                .badEvents(e.getBadEvents())
                .observedSliPercentage(e.getObservedSliPercentage())
                .targetSloPercentage(e.getTargetSloPercentage())
                .allowedBadEvents(e.getAllowedBadEvents())
                .budgetConsumedPercentage(e.getBudgetConsumedPercentage())
                .remainingBudgetPercentage(e.getRemainingBudgetPercentage())
                .burnRate(e.getBurnRate())
                .reliabilityState(e.getReliabilityState())
                .evidenceChecksumSha256(e.getEvidenceChecksumSha256())
                .evaluatedAt(e.getEvaluatedAt())
                .build();
    }

    private SloAlertRuleDto mapRuleToDto(SloAlertRuleEntity e) {
        return SloAlertRuleDto.builder()
                .id(e.getId())
                .ruleId(e.getRuleId())
                .sloId(e.getSloId())
                .name(e.getName())
                .alertType(e.getAlertType())
                .severity(e.getSeverity())
                .windowMinutes(e.getWindowMinutes())
                .burnRateThreshold(e.getBurnRateThreshold())
                .cooldownMinutes(e.getCooldownMinutes())
                .runbookUrl(e.getRunbookUrl())
                .isEnabled(e.getIsEnabled())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private SloAlertDto mapAlertToDto(SloAlertEntity e) {
        return SloAlertDto.builder()
                .id(e.getId())
                .alertId(e.getAlertId())
                .ruleId(e.getRuleId())
                .sloId(e.getSloId())
                .title(e.getTitle())
                .description(e.getDescription())
                .severity(e.getSeverity())
                .componentName(e.getComponentName())
                .state(e.getState())
                .dedupFingerprint(e.getDedupFingerprint())
                .observedValue(e.getObservedValue())
                .thresholdValue(e.getThresholdValue())
                .occurrenceCount(e.getOccurrenceCount())
                .firedAt(e.getFiredAt())
                .acknowledgedAt(e.getAcknowledgedAt())
                .resolvedAt(e.getResolvedAt())
                .acknowledgedBy(e.getAcknowledgedBy())
                .resolvedBy(e.getResolvedBy())
                .acknowledgmentNotes(e.getAcknowledgmentNotes())
                .evidenceChecksumSha256(e.getEvidenceChecksumSha256())
                .build();
    }

    private SloAuditLedgerDto mapLedgerToDto(SloAuditLedgerEntity e) {
        return SloAuditLedgerDto.builder()
                .id(e.getId())
                .eventId(e.getEventId())
                .entityId(e.getEntityId())
                .action(e.getAction())
                .previousState(e.getPreviousState())
                .newState(e.getNewState())
                .actor(e.getActor())
                .actorRole(e.getActorRole())
                .sha256Checksum(e.getSha256Checksum())
                .metadataJson(e.getMetadataJson())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

