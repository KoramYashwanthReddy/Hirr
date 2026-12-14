package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningAssessment;
import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningItemAssessment;
import com.hyrrapp.modules.recruitment.document.ScreeningCriteriaSnapshot;
import com.hyrrapp.modules.recruitment.document.ScreeningCriterionSnapshot;
import com.hyrrapp.modules.recruitment.enums.CriterionRuleType;
import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import com.hyrrapp.modules.recruitment.enums.ScreeningCriterionCategory;
import com.hyrrapp.modules.recruitment.enums.ScreeningRecommendation;
import com.hyrrapp.modules.recruitment.repository.ApplicationScreeningAssessmentRepository;
import com.hyrrapp.modules.recruitment.repository.ApplicationScreeningItemAssessmentRepository;
import com.hyrrapp.modules.recruitment.store.ScreeningCriteriaJsonStore;
import com.hyrrapp.modules.recruitment.service.CandidateScreeningRulesEngine;
import com.hyrrapp.modules.recruitment.service.ScreeningWorkflowService;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScreeningWorkflowServiceImpl implements ScreeningWorkflowService {

    private final ScreeningCriteriaJsonStore criteriaRepository;
    private final ApplicationScreeningAssessmentRepository assessmentRepository;
    private final ApplicationScreeningItemAssessmentRepository itemAssessmentRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;
    private final ObjectProvider<CandidateScreeningRulesEngine> candidateScreeningRulesEngineProvider;
    private final ObjectProvider<ApplicationLifecycleEngine> applicationLifecycleEngineProvider;

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));
    }

    @Override
    @Transactional
    public ScreeningCriteriaDto configureScreeningCriteria(Long companyId, Long jobId, ScreeningCriteriaDto dto, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        if (!companyId.equals(job.getCompanyId())) {
            throw new UnauthorizedException("Access denied: job does not belong to specified company");
        }

        // Deactivate previous active version if exists
        Optional<ScreeningCriteriaSnapshot> activeOpt = criteriaRepository.findByJobIdAndIsActiveTrue(jobId);
        int nextVersion = 1;
        if (activeOpt.isPresent()) {
            ScreeningCriteriaSnapshot active = activeOpt.get();
            active.setIsActive(false);
            criteriaRepository.save(active);
            nextVersion = active.getVersion() + 1;
        }

        ScreeningCriteriaSnapshot criteria = ScreeningCriteriaSnapshot.builder()
                .jobId(jobId)
                .companyId(companyId)
                .version(nextVersion)
                .title(dto.getTitle() != null ? dto.getTitle() : "Screening Criteria v" + nextVersion)
                .description(dto.getDescription())
                .minimumPassingScore(dto.getMinimumPassingScore() != null ? dto.getMinimumPassingScore() : BigDecimal.valueOf(70.0))
                .isWeighted(dto.getIsWeighted() != null ? dto.getIsWeighted() : true)
                .isActive(true)
                .build();

        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            int order = 0;
            for (ScreeningCriterionItemDto itemDto : dto.getItems()) {
                if (itemDto.getName() == null || itemDto.getName().isBlank()) {
                    throw new BadRequestException("Screening criterion item name cannot be blank");
                }
                if (itemDto.getWeight() != null && itemDto.getWeight() < 0) {
                    throw new BadRequestException("Screening criterion weight cannot be negative");
                }
                if (itemDto.getMinScore() != null && itemDto.getMaxScore() != null && itemDto.getMinScore() > itemDto.getMaxScore()) {
                    throw new BadRequestException("Screening criterion minScore cannot exceed maxScore");
                }

                ScreeningCriterionSnapshot item = ScreeningCriterionSnapshot.builder()
                        .criteria(criteria)
                        .name(itemDto.getName().trim())
                        .category(itemDto.getCategory() != null ? itemDto.getCategory() : ScreeningCriterionCategory.QUESTION)
                        .description(itemDto.getDescription())
                        .evaluationInstructions(itemDto.getEvaluationInstructions())
                        .isRequired(Boolean.TRUE.equals(itemDto.getIsRequired()))
                        .weight(itemDto.getWeight() != null ? itemDto.getWeight() : 20)
                        .minScore(itemDto.getMinScore() != null ? itemDto.getMinScore() : 1)
                        .maxScore(itemDto.getMaxScore() != null ? itemDto.getMaxScore() : 5)
                        .ruleType(itemDto.getRuleType() != null ? itemDto.getRuleType() : CriterionRuleType.RATING_SCALE)
                        .displayOrder(order++)
                        .build();
                criteria.getItems().add(item);
            }
        }

        ScreeningCriteriaSnapshot savedCriteria = criteriaRepository.save(criteria);

        job.setHasScreeningQuestions(true);
        jobPostingRepository.save(job);

        recordAuditLog("CONFIGURE_SCREENING_CRITERIA", companyId, "JOB", jobId, user,
                "Configured screening criteria v" + nextVersion + " with " + savedCriteria.getItems().size() + " items");

        return mapCriteriaToDto(savedCriteria);
    }

    @Override
    @Transactional(readOnly = true)
    public ScreeningCriteriaDto getActiveCriteriaForJob(Long companyId, Long jobId) {
        ScreeningCriteriaSnapshot criteria = criteriaRepository.findByJobIdAndIsActiveTrue(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("No active screening criteria configured for job id: " + jobId));

        if (!companyId.equals(criteria.getCompanyId())) {
            throw new UnauthorizedException("Access denied: criteria does not belong to specified company");
        }

        return mapCriteriaToDto(criteria);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScreeningCriteriaDto> getCriteriaVersionsForJob(Long companyId, Long jobId) {
        List<ScreeningCriteriaSnapshot> list = criteriaRepository.findByJobIdOrderByVersionDesc(jobId);
        return list.stream()
                .filter(c -> companyId.equals(c.getCompanyId()))
                .map(this::mapCriteriaToDto)
                .toList();
    }

    @Override
    @Transactional
    public ScreeningAssessmentDto submitAssessment(Long companyId, ScreeningAssessmentSubmitRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        Long jobId = application.getJobId();
        Optional<ScreeningCriteriaSnapshot> criteriaOpt = criteriaRepository.findByJobIdAndIsActiveTrue(jobId);
        ScreeningCriteriaSnapshot criteria = criteriaOpt.orElse(null);
        int criteriaVersion = criteria != null ? criteria.getVersion() : 1;

        // Retrieve existing assessment or create new
        ApplicationScreeningAssessment assessment = assessmentRepository.findByApplicationId(application.getId())
                .orElse(ApplicationScreeningAssessment.builder()
                        .applicationId(application.getId())
                        .jobId(jobId)
                        .companyId(companyId)
                        .reviewerId(user.getId())
                        .reviewerName(user.getName() != null ? user.getName() : user.getEmail())
                        .reviewerEmail(user.getEmail())
                        .criteriaVersion(criteriaVersion)
                        .build());

        assessment.setReviewerId(user.getId());
        assessment.setReviewerName(user.getName() != null ? user.getName() : user.getEmail());
        assessment.setReviewerEmail(user.getEmail());
        assessment.setSummaryNotes(request.getSummaryNotes());
        assessment.setRecommendation(request.getRecommendation());

        boolean isDraft = Boolean.TRUE.equals(request.getIsDraft());
        boolean requestSecondReview = Boolean.TRUE.equals(request.getRequestSecondReview());

        // Deterministic Score Calculation
        List<ScreeningAssessmentItemDto> inputItems = request.getItems() != null ? request.getItems() : Collections.emptyList();
        int passedCount = 0;
        int failedCount = 0;
        boolean allRequiredPassed = true;
        double weightedScoreSum = 0.0;
        int totalWeights = 0;

        Map<Long, ScreeningCriterionSnapshot> criteriaItemMap = new HashMap<>();
        Map<String, ScreeningCriterionSnapshot> criteriaNameMap = new HashMap<>();
        if (criteria != null && criteria.getItems() != null) {
            for (ScreeningCriterionSnapshot ci : criteria.getItems()) {
                criteriaItemMap.put(ci.getId(), ci);
                if (ci.getName() != null) {
                    criteriaNameMap.put(ci.getName().trim().toLowerCase(), ci);
                }
            }
        }

        List<ApplicationScreeningItemAssessment> itemAssessments = new ArrayList<>();
        for (ScreeningAssessmentItemDto itemDto : inputItems) {
            ScreeningCriterionSnapshot def = null;
            if (itemDto.getCriterionItemId() != null) {
                def = criteriaItemMap.get(itemDto.getCriterionItemId());
            } else if (itemDto.getCriterionName() != null) {
                def = criteriaNameMap.get(itemDto.getCriterionName().trim().toLowerCase());
            }
            boolean isRequired = def != null && Boolean.TRUE.equals(def.getIsRequired());
            int weight = def != null && def.getWeight() != null ? def.getWeight() : 20;
            int maxScore = def != null && def.getMaxScore() != null ? def.getMaxScore() : 5;
            int minScore = def != null && def.getMinScore() != null ? def.getMinScore() : 1;

            boolean passed = Boolean.TRUE.equals(itemDto.getPassed());
            int score = itemDto.getScore() != null ? itemDto.getScore() : (passed ? maxScore : minScore);

            // Scale score to 0..100 percentage
            double itemPercent;
            if (def != null && def.getRuleType() == CriterionRuleType.PASS_FAIL) {
                itemPercent = passed ? 100.0 : 0.0;
            } else {
                itemPercent = Math.max(0.0, Math.min(100.0, ((double) score / maxScore) * 100.0));
                if (score < ((minScore + maxScore) / 2)) {
                    passed = false;
                }
            }

            if (passed) {
                passedCount++;
            } else {
                failedCount++;
                if (isRequired) {
                    allRequiredPassed = false;
                }
            }

            weightedScoreSum += (itemPercent * weight);
            totalWeights += weight;

            ApplicationScreeningItemAssessment itemEntity = ApplicationScreeningItemAssessment.builder()
                    .assessment(assessment)
                    // The logical criterion ID lives in the immutable snapshot. The legacy
                    // relational column still has a foreign key until the contract migration.
                    .criterionItemId(null)
                    .criterionSnapshot(criterionSnapshot(def, itemDto))
                    .criterionName(itemDto.getCriterionName() != null ? itemDto.getCriterionName() : (def != null ? def.getName() : "Criterion"))
                    .category(itemDto.getCategory() != null ? itemDto.getCategory() : (def != null ? def.getCategory().name() : "GENERAL"))
                    .score(score)
                    .passed(passed)
                    .notes(itemDto.getNotes())
                    .build();
            itemAssessments.add(itemEntity);
        }

        BigDecimal calculatedTotalScore = BigDecimal.ZERO;
        if (totalWeights > 0) {
            double finalScore = weightedScoreSum / totalWeights;
            calculatedTotalScore = BigDecimal.valueOf(finalScore).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal passingThreshold = criteria != null && criteria.getMinimumPassingScore() != null
                ? criteria.getMinimumPassingScore() : BigDecimal.valueOf(70.0);

        boolean isQualified = allRequiredPassed && (calculatedTotalScore.compareTo(passingThreshold) >= 0);

        assessment.setTotalScore(calculatedTotalScore);
        assessment.setPassedCriteriaCount(passedCount);
        assessment.setFailedCriteriaCount(failedCount);
        assessment.setIsQualified(isQualified);

        if (isDraft) {
            assessment.setStatus(ScreeningAssessmentStatus.IN_PROGRESS);
        } else if (requestSecondReview) {
            assessment.setStatus(ScreeningAssessmentStatus.NEEDS_REVIEW);
            assessment.setIsSecondReviewRequested(true);
            assessment.setSecondReviewerId(request.getSecondReviewerId());
            assessment.setSubmittedAt(LocalDateTime.now());
        } else {
            assessment.setStatus(ScreeningAssessmentStatus.COMPLETED);
            assessment.setSubmittedAt(LocalDateTime.now());

            // Automated Pipeline Progression through Canonical Module 14 Lifecycle Engine
            ApplicationLifecycleEngine lifecycleEngine = applicationLifecycleEngineProvider != null ? applicationLifecycleEngineProvider.getIfAvailable() : null;
            if (lifecycleEngine != null) {
                ApplicationStatus targetStatus = null;
                String transitionReason = null;
                if (request.getRecommendation() == ScreeningRecommendation.SHORTLIST) {
                    targetStatus = ApplicationStatus.SHORTLISTED;
                    transitionReason = "Screening assessment completed: Candidate Shortlisted with score " + calculatedTotalScore + "%";
                } else if (request.getRecommendation() == ScreeningRecommendation.REJECT) {
                    targetStatus = ApplicationStatus.REJECTED;
                    transitionReason = "Failed screening assessment: " + (request.getSummaryNotes() != null ? request.getSummaryNotes() : "Criteria not met");
                }

                if (targetStatus != null && (application.getStatus() == ApplicationStatus.APPLIED || application.getStatus() == ApplicationStatus.SCREENING)) {
                    try {
                        ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                                .applicationId(application.getId())
                                .targetStatus(targetStatus)
                                .actorEmail(user.getEmail())
                                .actorRole(user.getRole() != null ? user.getRole().name() : "RECRUITER")
                                .reason(transitionReason)
                                .expectedVersion(application.getVersion())
                                .build();
                        lifecycleEngine.executeTransition(cmd);
                    } catch (Exception ex) {
                        log.warn("Lifecycle transition to {} for application ID {} failed: {}", targetStatus, application.getId(), ex.getMessage());
                    }
                }
            } else {
                // Fallback direct update if lifecycle engine bean is not available
                if (request.getRecommendation() == ScreeningRecommendation.SHORTLIST) {
                    if (application.getStatus() == ApplicationStatus.APPLIED || application.getStatus() == ApplicationStatus.SCREENING) {
                        ApplicationStatus prev = application.getStatus();
                        application.setStatus(ApplicationStatus.SHORTLISTED);
                        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                                .application(application)
                                .previousStatus(prev)
                                .newStatus(ApplicationStatus.SHORTLISTED)
                                .changedAt(LocalDateTime.now())
                                .changedBy(user)
                                .reason("Screening assessment completed: Candidate Shortlisted with score " + calculatedTotalScore + "%")
                                .build();
                        application.getStatusHistory().add(history);
                        jobApplicationRepository.save(application);
                    }
                } else if (request.getRecommendation() == ScreeningRecommendation.REJECT) {
                    if (application.getStatus() == ApplicationStatus.APPLIED || application.getStatus() == ApplicationStatus.SCREENING) {
                        ApplicationStatus prev = application.getStatus();
                        application.setStatus(ApplicationStatus.REJECTED);
                        application.setRejectionReason("Failed screening assessment: " + (request.getSummaryNotes() != null ? request.getSummaryNotes() : "Criteria not met"));
                        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                                .application(application)
                                .previousStatus(prev)
                                .newStatus(ApplicationStatus.REJECTED)
                                .changedAt(LocalDateTime.now())
                                .changedBy(user)
                                .reason("Screening assessment completed: Candidate Rejected")
                                .build();
                        application.getStatusHistory().add(history);
                        jobApplicationRepository.save(application);
                    }
                }
            }
        }

        assessment.getItemAssessments().clear();
        for (ApplicationScreeningItemAssessment it : itemAssessments) {
            it.setAssessment(assessment);
            assessment.getItemAssessments().add(it);
        }

        ApplicationScreeningAssessment saved = assessmentRepository.save(assessment);

        // Dispatch Notification if Second Review or Shortlist
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService != null && !isDraft) {
            try {
                if (requestSecondReview && request.getSecondReviewerId() != null) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(request.getSecondReviewerId())
                            .type(NotificationType.GENERAL)
                            .title("Second Screening Review Requested")
                            .message("Reviewer " + user.getEmail() + " requested your second opinion for candidate application #" + application.getId())
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .relatedResourceId(application.getId())
                            .build());
                } else if (application.getAssignedRecruiterId() != null && !application.getAssignedRecruiterId().equals(user.getId())) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(application.getAssignedRecruiterId())
                            .type(NotificationType.APPLICATION_STATUS_CHANGED)
                            .title("Screening Assessment Completed")
                            .message("Screening assessment completed for candidate application #" + application.getId() + " - Outcome: " + request.getRecommendation())
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .relatedResourceId(application.getId())
                            .build());
                }
            } catch (Exception e) {
                log.warn("Failed to dispatch screening notification: {}", e.getMessage());
            }
        }

        recordAuditLog("SUBMIT_SCREENING_ASSESSMENT", companyId, "JOB_APPLICATION", application.getId(), user,
                "Screening assessment submitted: status=" + saved.getStatus() + ", score=" + calculatedTotalScore + ", qualified=" + isQualified);

        return mapAssessmentToDto(saved);
    }

    private ObjectNode criterionSnapshot(ScreeningCriterionSnapshot definition, ScreeningAssessmentItemDto input) {
        ObjectNode snapshot = JsonNodeFactory.instance.objectNode();
        if (definition != null) {
            snapshot.put("id", definition.getId());
            snapshot.put("name", definition.getName());
            snapshot.put("category", definition.getCategory() != null ? definition.getCategory().name() : null);
            snapshot.put("description", definition.getDescription());
            snapshot.put("evaluationInstructions", definition.getEvaluationInstructions());
            snapshot.put("isRequired", Boolean.TRUE.equals(definition.getIsRequired()));
            if (definition.getWeight() != null) snapshot.put("weight", definition.getWeight());
            if (definition.getMinScore() != null) snapshot.put("minScore", definition.getMinScore());
            if (definition.getMaxScore() != null) snapshot.put("maxScore", definition.getMaxScore());
            snapshot.put("ruleType", definition.getRuleType() != null ? definition.getRuleType().name() : null);
            if (definition.getDisplayOrder() != null) snapshot.put("displayOrder", definition.getDisplayOrder());
        } else {
            snapshot.put("id", input.getCriterionItemId());
            snapshot.put("name", input.getCriterionName());
            snapshot.put("category", input.getCategory());
        }
        return snapshot;
    }

    @Override
    @Transactional(readOnly = true)
    public ScreeningAssessmentDto getAssessmentByApplication(Long companyId, Long applicationId) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        ApplicationScreeningAssessment assessment = assessmentRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("No screening assessment found for application id: " + applicationId));

        return mapAssessmentToDto(assessment);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ScreeningAssessmentDto> getScreeningQueue(Long companyId, ScreeningAssessmentStatus status, Long reviewerId, Pageable pageable) {
        Page<ApplicationScreeningAssessment> page;
        if (reviewerId != null) {
            page = assessmentRepository.findByReviewerId(reviewerId, pageable);
        } else if (status != null) {
            page = assessmentRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else {
            page = assessmentRepository.findByCompanyId(companyId, pageable);
        }

        return PageResponse.of(page.map(this::mapAssessmentToDto));
    }

    private void recordAuditLog(String action, Long companyId, String targetType, Long targetId, User actor, String details) {
        SuperAdminAuditLogRepository auditRepo = auditLogRepositoryProvider.getIfAvailable();
        if (auditRepo != null) {
            try {
                SuperAdminAuditLog audit = SuperAdminAuditLog.builder()
                        .action(action)
                        .category(AuditCategory.APPLICATION_LIFECYCLE.name())
                        .severity(AuditSeverity.INFO)
                        .actorEmail(actor.getEmail())
                        .actorId(actor.getId())
                        .tenantId(companyId)
                        .targetId(targetId)
                        .details(details)
                        .build();
                auditRepo.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist recruitment audit log: {}", e.getMessage());
            }
        }
    }

    private ScreeningCriteriaDto mapCriteriaToDto(ScreeningCriteriaSnapshot criteria) {
        List<ScreeningCriterionItemDto> items = criteria.getItems() != null ? criteria.getItems().stream()
                .map(i -> ScreeningCriterionItemDto.builder()
                        .id(i.getId())
                        .name(i.getName())
                        .category(i.getCategory())
                        .description(i.getDescription())
                        .evaluationInstructions(i.getEvaluationInstructions())
                        .isRequired(i.getIsRequired())
                        .weight(i.getWeight())
                        .minScore(i.getMinScore())
                        .maxScore(i.getMaxScore())
                        .ruleType(i.getRuleType())
                        .displayOrder(i.getDisplayOrder())
                        .build())
                .toList() : Collections.emptyList();

        return ScreeningCriteriaDto.builder()
                .id(criteria.getId())
                .jobId(criteria.getJobId())
                .companyId(criteria.getCompanyId())
                .version(criteria.getVersion())
                .title(criteria.getTitle())
                .description(criteria.getDescription())
                .minimumPassingScore(criteria.getMinimumPassingScore())
                .isWeighted(criteria.getIsWeighted())
                .isActive(criteria.getIsActive())
                .items(items)
                .createdAt(criteria.getCreatedAt())
                .updatedAt(criteria.getUpdatedAt())
                .build();
    }

    private ScreeningAssessmentDto mapAssessmentToDto(ApplicationScreeningAssessment assessment) {
        List<ScreeningAssessmentItemDto> itemDtos = assessment.getItemAssessments() != null ? assessment.getItemAssessments().stream()
                .map(i -> ScreeningAssessmentItemDto.builder()
                        .id(i.getId())
                        .criterionItemId(i.getCriterionSnapshot() != null && i.getCriterionSnapshot().path("id").isNumber()
                                ? Long.valueOf(i.getCriterionSnapshot().path("id").asLong()) : i.getCriterionItemId())
                        .criterionName(i.getCriterionName())
                        .category(i.getCategory())
                        .score(i.getScore())
                        .passed(i.getPassed())
                        .notes(i.getNotes())
                        .build())
                .toList() : Collections.emptyList();

        return ScreeningAssessmentDto.builder()
                .id(assessment.getId())
                .applicationId(assessment.getApplicationId())
                .jobId(assessment.getJobId())
                .companyId(assessment.getCompanyId())
                .reviewerId(assessment.getReviewerId())
                .reviewerName(assessment.getReviewerName())
                .reviewerEmail(assessment.getReviewerEmail())
                .criteriaVersion(assessment.getCriteriaVersion())
                .status(assessment.getStatus())
                .totalScore(assessment.getTotalScore())
                .percentageScore(assessment.getTotalScore())
                .passedCriteriaCount(assessment.getPassedCriteriaCount())
                .failedCriteriaCount(assessment.getFailedCriteriaCount())
                .isQualified(assessment.getIsQualified())
                .passedRequiredCriteria(assessment.getIsQualified())
                .recommendation(assessment.getRecommendation())
                .summaryNotes(assessment.getSummaryNotes())
                .isSecondReviewRequested(assessment.getIsSecondReviewRequested())
                .requestSecondReview(assessment.getIsSecondReviewRequested())
                .secondReviewerId(assessment.getSecondReviewerId())
                .submittedAt(assessment.getSubmittedAt())
                .items(itemDtos)
                .createdAt(assessment.getCreatedAt())
                .updatedAt(assessment.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateScreeningEvaluationResultDto evaluateApplication(Long companyId, Long applicationId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application", "id", applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        CandidateScreeningRulesEngine rulesEngine = candidateScreeningRulesEngineProvider.getIfAvailable();
        if (rulesEngine == null) {
            throw new IllegalStateException("CandidateScreeningRulesEngine is not configured in application context");
        }

        CandidateScreeningEvaluationResultDto result = rulesEngine.evaluateApplication(applicationId);
        recordAuditLog("EVALUATE_APPLICATION_SCREENING", companyId, "APPLICATION", applicationId, user,
                "Evaluated qualification rules for application #" + applicationId + ": Outcome=" + result.getOverallResult() + ", Score=" + result.getTotalScore() + "%");
        return result;
    }
}
