package com.hyrrapp.modules.jobs.authenticity.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.authenticity.dto.JobRiskAssessmentDto;
import com.hyrrapp.modules.jobs.authenticity.dto.JobRiskOverrideRequest;
import com.hyrrapp.modules.jobs.authenticity.dto.JobRiskRuleTriggerDto;
import com.hyrrapp.modules.jobs.authenticity.entity.JobRiskAssessment;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import com.hyrrapp.modules.jobs.authenticity.repository.JobFraudReportRepository;
import com.hyrrapp.modules.jobs.authenticity.repository.JobRiskAssessmentRepository;
import com.hyrrapp.modules.jobs.authenticity.rules.JobRiskRule;
import com.hyrrapp.modules.jobs.authenticity.rules.JobRiskRuleContext;
import com.hyrrapp.modules.jobs.authenticity.rules.JobRiskRuleResult;
import com.hyrrapp.modules.jobs.authenticity.service.EmployerVerificationService;
import com.hyrrapp.modules.jobs.authenticity.service.JobRiskAssessmentService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobRiskAssessmentServiceImpl implements JobRiskAssessmentService {

    private final JobPostingRepository jobPostingRepository;
    private final JobRiskAssessmentRepository riskAssessmentRepository;
    private final JobFraudReportRepository fraudReportRepository;
    private final EmployerVerificationService employerVerificationService;
    private final List<JobRiskRule> riskRules;
    private final ObjectMapper objectMapper;
    private final Optional<SuperAdminAuditLogService> auditLogService;

    @Override
    @Transactional
    public JobRiskAssessmentDto assessJobRisk(Long jobId, String triggerReason) {
        if (jobId == null) {
            throw new BadRequestException("Job ID must not be null for risk assessment");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + jobId));

        // Safety: preserve existing human moderation overrides against stale automation
        Optional<JobRiskAssessment> existingLatest = riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(jobId);
        if (existingLatest.isPresent() && Boolean.TRUE.equals(existingLatest.get().getIsOverridden())) {
            log.info("Job id={} has existing authorized human override by {}. Preserving override.",
                    jobId, existingLatest.get().getOverriddenBy());
            return mapToDto(existingLatest.get(), job);
        }

        boolean employerVerified = employerVerificationService.isEmployerVerified(job.getCompanyId(), job.getUserId());

        // Deterministic duplicate listing count: same title by same employer/poster
        long duplicateCount = 0;
        if (job.getCompanyId() != null && job.getTitle() != null) {
            duplicateCount = jobPostingRepository.countByCompanyIdAndTitleIgnoreCase(job.getCompanyId(), job.getTitle());
        } else if (job.getUserId() != null && job.getTitle() != null) {
            duplicateCount = jobPostingRepository.countByUserIdAndTitleIgnoreCase(job.getUserId(), job.getTitle());
        }

        long abuseCount = fraudReportRepository.countByJobId(jobId);

        JobRiskRuleContext context = JobRiskRuleContext.builder()
                .job(job)
                .employerVerified(employerVerified)
                .recentDuplicateCount(duplicateCount)
                .reportedAbuseCount(abuseCount)
                .build();

        int totalPoints = 0;
        boolean requiresReview = false;
        List<JobRiskRuleTriggerDto> triggeredList = new ArrayList<>();

        for (JobRiskRule rule : riskRules) {
            try {
                JobRiskRuleResult result = rule.evaluate(context);
                if (result != null && result.isTriggered()) {
                    totalPoints += result.getPoints();
                    if (result.isRequiresReview()) {
                        requiresReview = true;
                    }
                    triggeredList.add(JobRiskRuleTriggerDto.builder()
                            .ruleId(result.getRuleId())
                            .ruleName(result.getRuleName())
                            .severity(result.getSeverity())
                            .pointValue(result.getPoints())
                            .reason(result.getReason())
                            .evidenceSnippet(result.getEvidenceSnippet())
                            .build());
                }
            } catch (Exception ex) {
                log.warn("Error evaluating risk rule {}: {}", rule.getRuleId(), ex.getMessage());
            }
        }

        int normalizedScore = Math.min(100, Math.max(0, totalPoints));
        JobRiskLevel riskLevel;
        if (normalizedScore >= 75) {
            riskLevel = JobRiskLevel.CRITICAL;
            requiresReview = true;
        } else if (normalizedScore >= 50) {
            riskLevel = JobRiskLevel.HIGH;
            requiresReview = true;
        } else if (normalizedScore >= 25) {
            riskLevel = JobRiskLevel.MEDIUM;
        } else {
            riskLevel = JobRiskLevel.LOW;
        }

        JobRiskAssessmentStatus status = requiresReview
                ? JobRiskAssessmentStatus.UNDER_REVIEW
                : (riskLevel == JobRiskLevel.LOW ? JobRiskAssessmentStatus.CLEARED : JobRiskAssessmentStatus.EVALUATED);

        String triggeredRulesJson = "[]";
        try {
            triggeredRulesJson = objectMapper.writeValueAsString(triggeredList);
        } catch (Exception e) {
            log.warn("Failed to serialize triggered risk rules: {}", e.getMessage());
        }

        JobRiskAssessment assessment = JobRiskAssessment.builder()
                .jobId(jobId)
                .ruleSetVersion("v1.0")
                .assessmentTimestamp(LocalDateTime.now())
                .triggerReason(triggerReason != null ? triggerReason : "LIFECYCLE_EVALUATION")
                .riskLevel(riskLevel)
                .riskScore(normalizedScore)
                .requiresReview(requiresReview)
                .triggeredRulesJson(triggeredRulesJson)
                .status(status)
                .isOverridden(false)
                .build();

        JobRiskAssessment saved = riskAssessmentRepository.save(assessment);
        log.info("Job id={} evaluated for risk: level={}, score={}, requiresReview={}, triggeredRulesCount={}",
                jobId, riskLevel, normalizedScore, requiresReview, triggeredList.size());

        if (requiresReview || riskLevel == JobRiskLevel.CRITICAL || riskLevel == JobRiskLevel.HIGH) {
            auditSafe("JOB_RISK_FLAGGED",
                    "Job #" + jobId + " flagged with " + riskLevel + " risk (" + normalizedScore + " pts). Requires review: " + requiresReview,
                    "JOB", jobId, "risk-engine");
        }

        return mapToDto(saved, job);
    }

    @Override
    @Transactional(readOnly = true)
    public JobRiskAssessmentDto getLatestAssessment(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + jobId));

        JobRiskAssessment assessment = riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(jobId)
                .orElseGet(() -> {
                    // Lazy-evaluate if never assessed before
                    return null;
                });

        if (assessment == null) {
            return assessJobRisk(jobId, "ON_DEMAND_QUERY");
        }

        return mapToDto(assessment, job);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRiskAssessmentDto> getAssessments(JobRiskLevel level, Boolean requiresReview,
                                                            JobRiskAssessmentStatus status, Long jobId,
                                                            Pageable pageable) {
        Page<JobRiskAssessment> page = riskAssessmentRepository.findFiltered(level, requiresReview, status, jobId, pageable);
        return PageResponse.<JobRiskAssessmentDto>builder()
                .content(page.getContent().stream().map(a -> {
                    JobPosting j = jobPostingRepository.findById(a.getJobId()).orElse(null);
                    return mapToDto(a, j);
                }).toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional
    public JobRiskAssessmentDto overrideAssessment(Long assessmentId, JobRiskOverrideRequest request, String actorEmail) {
        if (assessmentId == null) {
            throw new BadRequestException("Assessment ID must not be null");
        }
        if (request == null || request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new BadRequestException("Override reason is strictly mandatory");
        }

        JobRiskAssessment assessment = riskAssessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("JobRiskAssessment not found with id: " + assessmentId));

        assessment.setIsOverridden(true);
        assessment.setOverriddenBy(actorEmail != null ? actorEmail : "moderator");
        assessment.setOverrideReason(request.getReason().trim());
        assessment.setStatus(JobRiskAssessmentStatus.OVERRIDDEN);
        assessment.setRequiresReview(false);

        JobRiskAssessment saved = riskAssessmentRepository.save(assessment);
        JobPosting job = jobPostingRepository.findById(saved.getJobId()).orElse(null);

        log.info("JobRiskAssessment id={} overridden by {}: {}", assessmentId, actorEmail, request.getReason());

        auditSafe("JOB_RISK_OVERRIDDEN",
                "Assessment #" + assessmentId + " for Job #" + saved.getJobId() + " overridden by " + actorEmail + ": " + request.getReason(),
                "JOB", saved.getJobId(), actorEmail);

        return mapToDto(saved, job);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEligibleForPublication(Long jobId) {
        JobRiskAssessment assessment = riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(jobId)
                .orElse(null);

        if (assessment == null) {
            return true;
        }

        if (Boolean.TRUE.equals(assessment.getIsOverridden())) {
            return true;
        }

        return !Boolean.TRUE.equals(assessment.getRequiresReview()) &&
               assessment.getRiskLevel() != JobRiskLevel.CRITICAL &&
               assessment.getRiskLevel() != JobRiskLevel.HIGH;
    }

    private void auditSafe(String action, String details, String targetType, Long targetId, String actorEmail) {
        if (auditLogService.isEmpty()) return;
        try {
            auditLogService.get().logAction(
                    null,
                    actorEmail,
                    targetId,
                    null,
                    action,
                    details,
                    targetType,
                    AuditSeverity.HIGH,
                    "SUCCESS",
                    null,
                    "{\"jobId\":" + targetId + ",\"action\":\"" + action + "\"}"
            );
        } catch (Exception ex) {
            log.warn("Failed to audit risk event: {}", ex.getMessage());
        }
    }

    private JobRiskAssessmentDto mapToDto(JobRiskAssessment a, JobPosting job) {
        if (a == null) {
            return null;
        }
        List<JobRiskRuleTriggerDto> triggered = Collections.emptyList();
        if (a.getTriggeredRulesJson() != null && !a.getTriggeredRulesJson().isBlank()) {
            try {
                triggered = objectMapper.readValue(a.getTriggeredRulesJson(), new TypeReference<List<JobRiskRuleTriggerDto>>() {});
            } catch (Exception ignored) {
            }
        }

        String jobTitle = (job != null && job.getTitle() != null) ? job.getTitle() : "Job #" + a.getJobId();
        String companyName = (job != null && job.getCompany() != null) ? job.getCompany() : "Unknown";

        return JobRiskAssessmentDto.builder()
                .id(a.getId())
                .jobId(a.getJobId())
                .jobTitle(jobTitle)
                .companyName(companyName)
                .ruleSetVersion(a.getRuleSetVersion())
                .assessmentTimestamp(a.getAssessmentTimestamp())
                .triggerReason(a.getTriggerReason())
                .riskLevel(a.getRiskLevel())
                .riskScore(a.getRiskScore())
                .requiresReview(a.getRequiresReview())
                .status(a.getStatus())
                .isOverridden(a.getIsOverridden())
                .overriddenBy(a.getOverriddenBy())
                .overrideReason(a.getOverrideReason())
                .triggeredRules(triggered)
                .build();
    }
}
