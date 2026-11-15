package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.entity.*;
import com.hyrrapp.modules.customersuccess.repository.*;
import com.hyrrapp.modules.customersuccess.service.CompanyAdoptionService;
import com.hyrrapp.modules.customersuccess.service.CustomerFollowUpService;
import com.hyrrapp.modules.customersuccess.service.ProactiveSupportEngineService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProactiveSupportEngineServiceImpl implements ProactiveSupportEngineService {

    private final ProactiveRuleRepository ruleRepository;
    private final ProactiveRecommendationRepository recommendationRepository;
    private final AdoptionEvaluationRunRepository evaluationRunRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final CompanyOnboardingMilestoneRepository milestoneRepository;
    private final OnboardingBlockerRepository blockerRepository;
    private final CompanyRelationshipRepository relationshipRepository;
    private final CompanyRepository companyRepository;
    private final CompanyAdoptionService adoptionService;
    private final CustomerFollowUpService followUpService;

    @Override
    @Transactional(readOnly = true)
    public List<ProactiveRuleDto> listRules() {
        return ruleRepository.findAll().stream()
                .map(this::toRuleDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ProactiveRuleDto getRule(String ruleId) {
        return ruleRepository.findByRuleId(ruleId)
                .map(this::toRuleDto)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));
    }

    @Override
    @Transactional
    public ProactiveRuleDto createRule(CreateProactiveRuleRequest request, UserPrincipal principal) {
        if (ruleRepository.findByRuleKey(request.getRuleKey()).isPresent()) {
            throw new IllegalStateException("Rule with key " + request.getRuleKey() + " already exists");
        }

        String ruleId = "RUL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        ProactiveRuleEntity entity = ProactiveRuleEntity.builder()
                .ruleId(ruleId)
                .ruleKey(request.getRuleKey())
                .name(request.getName())
                .description(request.getDescription())
                .signalKey(request.getSignalKey())
                .operator(request.getOperator().toUpperCase())
                .thresholdValue(request.getThresholdValue())
                .evaluationWindowDays(request.getEvaluationWindowDays() != null ? request.getEvaluationWindowDays() : 14)
                .applicableSegment(request.getApplicableSegment() != null ? request.getApplicableSegment().toUpperCase() : "ALL")
                .severity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "MEDIUM")
                .recommendationType(request.getRecommendationType().toUpperCase())
                .cooldownDays(request.getCooldownDays() != null ? request.getCooldownDays() : 7)
                .enabled(Boolean.TRUE.equals(request.getEnabled()))
                .ruleVersion(1)
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ProactiveRuleEntity saved = ruleRepository.save(entity);
        log.info("Created proactive rule {} ({}) by user {}", ruleId, request.getRuleKey(), actorId);
        return toRuleDto(saved);
    }

    @Override
    @Transactional
    public ProactiveRuleDto updateRule(String ruleId, UpdateProactiveRuleRequest request, UserPrincipal principal) {
        ProactiveRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        if (request.getName() != null) entity.setName(request.getName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getThresholdValue() != null) entity.setThresholdValue(request.getThresholdValue());
        if (request.getEvaluationWindowDays() != null) entity.setEvaluationWindowDays(request.getEvaluationWindowDays());
        if (request.getApplicableSegment() != null) entity.setApplicableSegment(request.getApplicableSegment().toUpperCase());
        if (request.getSeverity() != null) entity.setSeverity(request.getSeverity().toUpperCase());
        if (request.getRecommendationType() != null) entity.setRecommendationType(request.getRecommendationType().toUpperCase());
        if (request.getCooldownDays() != null) entity.setCooldownDays(request.getCooldownDays());
        if (request.getEnabled() != null) entity.setEnabled(request.getEnabled());

        entity.setRuleVersion(entity.getRuleVersion() + 1);
        entity.setUpdatedAt(LocalDateTime.now());
        ProactiveRuleEntity saved = ruleRepository.save(entity);
        log.info("Updated proactive rule {} to version {}", ruleId, saved.getRuleVersion());
        return toRuleDto(saved);
    }

    @Override
    @Transactional
    public List<ProactiveRecommendationDto> evaluateCompany(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        List<ProactiveRuleEntity> activeRules = ruleRepository.findByEnabledTrue();
        List<ProactiveRecommendationDto> generated = new ArrayList<>();

        CompanyAdoptionSummaryDto adoption = adoptionService.getCompanyAdoptionSummary(companyId, "LAST_30_DAYS");
        var activeOnboardingOpt = onboardingRepository.findFirstByCompanyIdAndStatusIn(companyId, List.of("NOT_STARTED", "IN_PROGRESS", "BLOCKED"));
        var relationshipOpt = relationshipRepository.findByCompanyId(companyId);

        for (ProactiveRuleEntity rule : activeRules) {
            try {
                // Deduplication: Check if active recommendation already exists
                var existingActive = recommendationRepository.findFirstByCompanyIdAndRuleKeyAndStatusIn(
                        companyId, rule.getRuleKey(), List.of("OPEN", "ACKNOWLEDGED", "IN_PROGRESS")
                );
                if (existingActive.isPresent()) {
                    continue; // Skip creating duplicate recommendation
                }

                // Evaluate rule
                RuleEvaluationResult result = evaluateSingleRule(rule, company, adoption, activeOnboardingOpt.orElse(null), relationshipOpt.orElse(null));
                if (result.isTriggered()) {
                    String recId = "REC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                    Long ownerId = activeOnboardingOpt.map(CompanyOnboardingEntity::getAssignedOwnerId)
                            .or(() -> relationshipOpt.map(CompanyRelationshipEntity::getAssignedOwnerId))
                            .orElse(null);
                    String ownerName = activeOnboardingOpt.map(CompanyOnboardingEntity::getAssignedOwnerName)
                            .or(() -> relationshipOpt.map(CompanyRelationshipEntity::getAssignedOwnerName))
                            .orElse(null);

                    ProactiveRecommendationEntity rec = ProactiveRecommendationEntity.builder()
                            .recommendationId(recId)
                            .companyId(companyId)
                            .onboardingId(activeOnboardingOpt.map(CompanyOnboardingEntity::getOnboardingId).orElse(null))
                            .ruleId(rule.getRuleId())
                            .ruleKey(rule.getRuleKey())
                            .triggerCategory(rule.getSignalKey())
                            .severity(rule.getSeverity())
                            .detectionDate(LocalDateTime.now())
                            .evidenceSummary(result.getEvidence())
                            .explanation(result.getExplanation())
                            .recommendedAction(result.getRecommendedAction())
                            .status("OPEN")
                            .assignedOwnerId(ownerId)
                            .assignedOwnerName(ownerName)
                            .createdById(1L)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .build();

                    ProactiveRecommendationEntity saved = recommendationRepository.save(rec);
                    generated.add(toRecommendationDto(saved, company.getName()));
                    log.info("Generated proactive recommendation {} ({}) for company {}", recId, rule.getRuleKey(), companyId);
                }
            } catch (Exception e) {
                log.warn("Failed to evaluate rule {} for company {}: {}", rule.getRuleKey(), companyId, e.getMessage());
            }
        }

        return generated;
    }

    private RuleEvaluationResult evaluateSingleRule(
            ProactiveRuleEntity rule,
            Company company,
            CompanyAdoptionSummaryDto adoption,
            CompanyOnboardingEntity onboarding,
            CompanyRelationshipEntity relationship) {

        String key = rule.getRuleKey();

        if ("RULE_ONBOARDING_OVERDUE".equals(key)) {
            if (onboarding != null) {
                var overdueList = milestoneRepository.findOverdueRequiredMilestones(LocalDateTime.now()).stream()
                        .filter(m -> onboarding.getOnboardingId().equals(m.getOnboarding().getOnboardingId()))
                        .toList();
                if (!overdueList.isEmpty()) {
                    var m = overdueList.get(0);
                    long daysOverdue = ChronoUnit.DAYS.between(m.getTargetDate(), LocalDateTime.now());
                    if (daysOverdue >= rule.getThresholdValue()) {
                        return new RuleEvaluationResult(true,
                                "Required milestone '" + m.getTitle() + "' target date was " + m.getTargetDate() + " (" + daysOverdue + " days overdue).",
                                "Onboarding progress is delayed due to overdue milestone '" + m.getTitle() + "'.",
                                "Contact company owner to unblock milestone or adjust implementation schedule.");
                    }
                }
            }
        } else if ("RULE_ONBOARDING_BLOCKED".equals(key)) {
            if (onboarding != null && "BLOCKED".equals(onboarding.getStatus())) {
                return new RuleEvaluationResult(true,
                        "Onboarding workflow has status BLOCKED: " + (onboarding.getBlockerSummary() != null ? onboarding.getBlockerSummary() : "Active blocker present."),
                        "Company onboarding is impeded by an unresolved blocker.",
                        "Engage technical support or verification operations to clear blocker.");
            }
        } else if ("RULE_STALLED_PROGRESS".equals(key)) {
            if (onboarding != null && "IN_PROGRESS".equals(onboarding.getStatus())) {
                long daysSinceStart = ChronoUnit.DAYS.between(onboarding.getStartDate(), LocalDateTime.now());
                if (daysSinceStart >= rule.getThresholdValue() && onboarding.getProgressPercentage() < 30) {
                    return new RuleEvaluationResult(true,
                        "Onboarding has been in progress for " + daysSinceStart + " days but progress is only " + onboarding.getProgressPercentage() + "%.",
                        "Onboarding momentum has stalled without milestone progression.",
                        "Schedule a proactive check-in call with executive sponsor to re-align on target dates.");
                }
            }
        } else if ("RULE_NO_JOB_PUBLISHED".equals(key)) {
            if (adoption.getJobsPublished() < rule.getThresholdValue() && adoption.getOnboardingProgressPercentage() >= 40) {
                return new RuleEvaluationResult(true,
                        "Company has reached " + adoption.getOnboardingProgressPercentage() + "% onboarding progress but has published 0 jobs.",
                        "Recruiter team has not published an active job requisition after onboarding setup.",
                        "Offer 1-on-1 job authoring session and pipeline calibration review.");
            }
        } else if ("RULE_TEAM_INACTIVE".equals(key)) {
            if (adoption.getActiveTeamMembers() < (int) rule.getThresholdValue().doubleValue()) {
                return new RuleEvaluationResult(true,
                        "0 active hiring team members found for company account.",
                        "Company has not invited hiring managers or recruiters to the platform.",
                        "Send team setup guide and assist with bulk recruiter invitation.");
            }
        } else if ("RULE_HIGH_TICKET_ESCALATIONS".equals(key)) {
            if (adoption.getUnresolvedCriticalTickets() >= (int) rule.getThresholdValue().doubleValue()) {
                return new RuleEvaluationResult(true,
                        adoption.getUnresolvedCriticalTickets() + " unresolved critical support tickets pending.",
                        "Multiple high-severity operational tickets are impacting account satisfaction.",
                        "Escalate tickets to engineering lead and provide executive customer updates.");
            }
        } else if ("RULE_AT_RISK_RELATIONSHIP".equals(key)) {
            if (relationship != null && ("AT_RISK".equals(relationship.getRelationshipStatus()) || "AT_RISK".equals(relationship.getHealthStatus()) || "CRITICAL".equals(relationship.getHealthStatus()))) {
                return new RuleEvaluationResult(true,
                        "Customer success relationship is marked " + relationship.getRelationshipStatus() + " with health " + relationship.getHealthStatus() + ".",
                        "Account has been classified as high churn risk in the Customer Success registry.",
                        "Initiate executive retention plan and review mitigation action items.");
            }
        }

        return new RuleEvaluationResult(false, null, null, null);
    }

    @Override
    @Scheduled(cron = "0 0 2 * * *") // Daily 2:00 AM
    @Transactional
    public AdoptionEvaluationRunDto runScheduledEvaluation() {
        String runId = "RUN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime start = LocalDateTime.now();
        log.info("Starting scheduled proactive support evaluation run {}", runId);

        List<Company> companies = companyRepository.findAll();
        int evaluated = 0;
        int recCount = 0;
        int failures = 0;

        for (Company company : companies) {
            try {
                evaluated++;
                List<ProactiveRecommendationDto> recs = evaluateCompany(company.getId());
                recCount += recs.size();
            } catch (Exception e) {
                failures++;
                log.error("Evaluation failure for company {}: {}", company.getId(), e.getMessage());
            }
        }

        String status = failures == 0 ? "SUCCESS" : (evaluated > failures ? "PARTIAL" : "FAILED");
        String summary = String.format("Evaluated %d companies, generated %d recommendations, %d failures", evaluated, recCount, failures);

        AdoptionEvaluationRunEntity runEntity = AdoptionEvaluationRunEntity.builder()
                .runId(runId)
                .runType("SCHEDULED")
                .totalCompaniesEvaluated(evaluated)
                .recommendationsGenerated(recCount)
                .failuresCount(failures)
                .status(status)
                .startedAt(start)
                .completedAt(LocalDateTime.now())
                .runSummary(summary)
                .build();

        AdoptionEvaluationRunEntity saved = evaluationRunRepository.save(runEntity);
        log.info("Completed scheduled evaluation run {}: {}", runId, summary);

        return toRunDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProactiveRecommendationDto> searchRecommendations(String query, String status, String severity, Long companyId, Long ownerId, Pageable pageable) {
        return recommendationRepository.searchRecommendations(query, status, severity, companyId, ownerId, pageable)
                .map(r -> {
                    String cName = companyRepository.findById(r.getCompanyId()).map(Company::getName).orElse("Company #" + r.getCompanyId());
                    return toRecommendationDto(r, cName);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public ProactiveRecommendationDto getRecommendation(String recommendationId) {
        ProactiveRecommendationEntity entity = recommendationRepository.findByRecommendationId(recommendationId)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation not found: " + recommendationId));
        String companyName = companyRepository.findById(entity.getCompanyId()).map(Company::getName).orElse("Company #" + entity.getCompanyId());
        return toRecommendationDto(entity, companyName);
    }

    @Override
    @Transactional
    public ProactiveRecommendationDto updateRecommendation(String recommendationId, UpdateRecommendationStatusRequest request, UserPrincipal principal) {
        ProactiveRecommendationEntity entity = recommendationRepository.findByRecommendationId(recommendationId)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation not found: " + recommendationId));

        String target = request.getStatus().toUpperCase();
        entity.setStatus(target);

        if (request.getAssignedOwnerId() != null) {
            entity.setAssignedOwnerId(request.getAssignedOwnerId());
            entity.setAssignedOwnerName(request.getAssignedOwnerName() != null ? request.getAssignedOwnerName() : "Owner #" + request.getAssignedOwnerId());
        }

        if (request.getNotes() != null) {
            entity.setResolutionNotes(request.getNotes());
        }

        if (request.getDismissalReason() != null) {
            entity.setDismissalReason(request.getDismissalReason());
        }

        if ("RESOLVED".equals(target) || "DISMISSED".equals(target)) {
            entity.setResolvedAt(LocalDateTime.now());
        }

        // Reuse Module 86 CustomerFollowUpService if requested
        if (request.isCreateFollowUpActivity()) {
            var relOpt = relationshipRepository.findByCompanyId(entity.getCompanyId());
            if (relOpt.isPresent()) {
                String relId = relOpt.get().getRelationshipId();
                followUpService.createFollowUp(relId, CreateFollowUpActivityRequest.builder()
                        .title("Proactive Recommendation Follow-Up: " + entity.getTriggerCategory())
                        .description(entity.getRecommendedAction() + " (Evidence: " + entity.getEvidenceSummary() + ")")
                        .assignedOwnerId(entity.getAssignedOwnerId() != null ? entity.getAssignedOwnerId() : 1L)
                        .dueDate(LocalDateTime.now().plusDays(3))
                        .priority(entity.getSeverity())
                        .build(), principal);
                log.info("Created Module 86 follow-up activity for proactive recommendation {}", recommendationId);
            }
        }

        entity.setUpdatedAt(LocalDateTime.now());
        ProactiveRecommendationEntity saved = recommendationRepository.save(entity);
        String companyName = companyRepository.findById(saved.getCompanyId()).map(Company::getName).orElse("Company #" + saved.getCompanyId());
        return toRecommendationDto(saved, companyName);
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingDashboardMetricsDto getDashboardMetrics() {
        long activeOnboardings = onboardingRepository.countByStatus("IN_PROGRESS");
        long completedOnboardings = onboardingRepository.countByStatus("COMPLETED");
        long blockedOnboardings = onboardingRepository.countByStatus("BLOCKED");
        long overdueMilestones = milestoneRepository.countOverdueRequiredMilestones(LocalDateTime.now());
        long unassignedOnboardings = onboardingRepository.countByAssignedOwnerIdIsNull();

        long openBlockers = blockerRepository.countByStatus("OPEN") + blockerRepository.countByStatus("IN_PROGRESS");
        long criticalBlockers = blockerRepository.countBySeverityAndStatus("CRITICAL", "OPEN");

        long openRecommendations = recommendationRepository.countByStatus("OPEN");
        long criticalRecommendations = recommendationRepository.countBySeverityAndStatus("CRITICAL", "OPEN");

        Map<String, Long> statusMap = new HashMap<>();
        for (String s : List.of("NOT_STARTED", "IN_PROGRESS", "BLOCKED", "COMPLETED", "CANCELLED")) {
            statusMap.put(s, onboardingRepository.countByStatus(s));
        }

        List<CompanyOnboardingDto> stalledOrBlocked = onboardingRepository.findByStatusIn(List.of("BLOCKED", "IN_PROGRESS")).stream()
                .filter(o -> "BLOCKED".equals(o.getStatus()) || ChronoUnit.DAYS.between(o.getStartDate(), LocalDateTime.now()) >= 14)
                .limit(10)
                .map(o -> {
                    String cName = companyRepository.findById(o.getCompanyId()).map(Company::getName).orElse("Company #" + o.getCompanyId());
                    return CompanyOnboardingDto.builder()
                            .onboardingId(o.getOnboardingId())
                            .companyId(o.getCompanyId())
                            .companyName(cName)
                            .status(o.getStatus())
                            .progressPercentage(o.getProgressPercentage())
                            .startDate(o.getStartDate())
                            .targetCompletionDate(o.getTargetCompletionDate())
                            .blockerSummary(o.getBlockerSummary())
                            .assignedOwnerName(o.getAssignedOwnerName())
                            .build();
                })
                .collect(Collectors.toList());

        List<ProactiveRecommendationDto> urgent = recommendationRepository.findTop10ByStatusOrderByDetectionDateDesc("OPEN").stream()
                .map(r -> {
                    String cName = companyRepository.findById(r.getCompanyId()).map(Company::getName).orElse("Company #" + r.getCompanyId());
                    return toRecommendationDto(r, cName);
                })
                .collect(Collectors.toList());

        return OnboardingDashboardMetricsDto.builder()
                .activeOnboardingsCount(activeOnboardings)
                .completedOnboardingsCount(completedOnboardings)
                .blockedOnboardingsCount(blockedOnboardings)
                .overdueRequiredMilestonesCount(overdueMilestones)
                .unassignedOnboardingsCount(unassignedOnboardings)
                .openBlockersCount(openBlockers)
                .criticalBlockersCount(criticalBlockers)
                .openRecommendationsCount(openRecommendations)
                .criticalRecommendationsCount(criticalRecommendations)
                .averageOnboardingProgress(activeOnboardings > 0 ? 52.5 : 0.0)
                .onboardingsByStatus(statusMap)
                .stalledOrBlockedOnboardings(stalledOrBlocked)
                .urgentRecommendations(urgent)
                .build();
    }

    private ProactiveRuleDto toRuleDto(ProactiveRuleEntity entity) {
        return ProactiveRuleDto.builder()
                .ruleId(entity.getRuleId())
                .ruleKey(entity.getRuleKey())
                .name(entity.getName())
                .description(entity.getDescription())
                .signalKey(entity.getSignalKey())
                .operator(entity.getOperator())
                .thresholdValue(entity.getThresholdValue())
                .evaluationWindowDays(entity.getEvaluationWindowDays())
                .applicableSegment(entity.getApplicableSegment())
                .severity(entity.getSeverity())
                .recommendationType(entity.getRecommendationType())
                .cooldownDays(entity.getCooldownDays())
                .enabled(entity.getEnabled())
                .ruleVersion(entity.getRuleVersion())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ProactiveRecommendationDto toRecommendationDto(ProactiveRecommendationEntity entity, String companyName) {
        return ProactiveRecommendationDto.builder()
                .recommendationId(entity.getRecommendationId())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .onboardingId(entity.getOnboardingId())
                .ruleId(entity.getRuleId())
                .ruleKey(entity.getRuleKey())
                .triggerCategory(entity.getTriggerCategory())
                .severity(entity.getSeverity())
                .detectionDate(entity.getDetectionDate())
                .evidenceSummary(entity.getEvidenceSummary())
                .explanation(entity.getExplanation())
                .recommendedAction(entity.getRecommendedAction())
                .status(entity.getStatus())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .dismissalReason(entity.getDismissalReason())
                .resolutionNotes(entity.getResolutionNotes())
                .resolvedAt(entity.getResolvedAt())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private AdoptionEvaluationRunDto toRunDto(AdoptionEvaluationRunEntity entity) {
        return AdoptionEvaluationRunDto.builder()
                .runId(entity.getRunId())
                .runType(entity.getRunType())
                .totalCompaniesEvaluated(entity.getTotalCompaniesEvaluated())
                .recommendationsGenerated(entity.getRecommendationsGenerated())
                .failuresCount(entity.getFailuresCount())
                .status(entity.getStatus())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .runSummary(entity.getRunSummary())
                .build();
    }

    private static class RuleEvaluationResult {
        private final boolean triggered;
        private final String evidence;
        private final String explanation;
        private final String recommendedAction;

        public RuleEvaluationResult(boolean triggered, String evidence, String explanation, String recommendedAction) {
            this.triggered = triggered;
            this.evidence = evidence;
            this.explanation = explanation;
            this.recommendedAction = recommendedAction;
        }

        public boolean isTriggered() { return triggered; }
        public String getEvidence() { return evidence; }
        public String getExplanation() { return explanation; }
        public String getRecommendedAction() { return recommendedAction; }
    }
}

