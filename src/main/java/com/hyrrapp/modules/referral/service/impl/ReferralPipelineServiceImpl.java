package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.repository.ReferralLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralPipelineService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Production-ready implementation of Module 79:
 * Referral Pipeline Monitoring & Candidate Progress Management UI.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralPipelineServiceImpl implements ReferralPipelineService {

    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralLifecycleHistoryRepository historyRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationStatusHistoryRepository applicationStatusHistoryRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final UserRepository userRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;

    @Override
    @Transactional(readOnly = true)
    public RecruiterReferralPipelineSummaryDto getPipelineSummary(Authentication authentication, Long companyId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);
        log.info("Generating referral pipeline summary for companyId={}", effectiveCompanyId);

        List<ReferralSubmissionEntity> submissions = submissionRepository.findByCompanyId(effectiveCompanyId);
        if (submissions.isEmpty()) {
            return RecruiterReferralPipelineSummaryDto.builder()
                    .companyId(effectiveCompanyId)
                    .totalReferrals(0)
                    .awaitingReviewCount(0)
                    .inEvaluationCount(0)
                    .hiredCount(0)
                    .terminalInactiveCount(0)
                    .attentionRequiredCount(0)
                    .recentUpdatesCount(0)
                    .generatedAt(LocalDateTime.now())
                    .build();
        }

        // Batch load job applications to accurately determine stage and attention
        Set<Long> appIds = submissions.stream()
                .map(ReferralSubmissionEntity::getJobApplicationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, JobApplication> appMap = appIds.isEmpty()
                ? Collections.emptyMap()
                : jobApplicationRepository.findAllById(appIds).stream()
                .collect(Collectors.toMap(JobApplication::getId, Function.identity()));

        long awaitingReview = 0;
        long inEvaluation = 0;
        long hired = 0;
        long terminalInactive = 0;
        long attentionRequired = 0;
        long recentUpdates = 0;

        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);

        for (ReferralSubmissionEntity sub : submissions) {
            JobApplication app = sub.getJobApplicationId() != null ? appMap.get(sub.getJobApplicationId()) : null;
            String stage = determineStageGroup(sub, app);

            switch (stage) {
                case "AWAITING_REVIEW" -> awaitingReview++;
                case "IN_EVALUATION" -> inEvaluation++;
                case "HIRED" -> hired++;
                case "CLOSED_INACTIVE" -> terminalInactive++;
            }

            if (determineAttentionType(sub, app) != null) {
                attentionRequired++;
            }

            LocalDateTime latestTimestamp = sub.getUpdatedAt() != null ? sub.getUpdatedAt() : sub.getSubmittedAt();
            if (latestTimestamp != null && latestTimestamp.isAfter(sevenDaysAgo)) {
                recentUpdates++;
            }
        }

        return RecruiterReferralPipelineSummaryDto.builder()
                .companyId(effectiveCompanyId)
                .totalReferrals(submissions.size())
                .awaitingReviewCount(awaitingReview)
                .inEvaluationCount(inEvaluation)
                .hiredCount(hired)
                .terminalInactiveCount(terminalInactive)
                .attentionRequiredCount(attentionRequired)
                .recentUpdatesCount(recentUpdates)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecruiterReferralPipelineItemDto> listPipeline(
            Authentication authentication,
            Long companyId,
            String search,
            Long jobId,
            Long campaignId,
            String stage,
            Boolean attentionOnly,
            Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);
        log.info("Listing referral pipeline for companyId={}, search='{}', jobId={}, campaignId={}, stage='{}', attentionOnly={}",
                effectiveCompanyId, search, jobId, campaignId, stage, attentionOnly);

        Specification<ReferralSubmissionEntity> spec = buildPipelineSpecification(
                effectiveCompanyId, search, jobId, campaignId, stage, attentionOnly);

        Page<ReferralSubmissionEntity> pagedSubmissions = submissionRepository.findAll(spec, pageable);
        if (pagedSubmissions.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        List<ReferralSubmissionEntity> content = pagedSubmissions.getContent();

        // 1. Batch load related applications
        Set<Long> appIds = content.stream()
                .map(ReferralSubmissionEntity::getJobApplicationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, JobApplication> appMap = appIds.isEmpty()
                ? Collections.emptyMap()
                : jobApplicationRepository.findAllById(appIds).stream()
                .collect(Collectors.toMap(JobApplication::getId, Function.identity()));

        // 2. Batch load related job postings
        Set<Long> jobIds = content.stream()
                .map(ReferralSubmissionEntity::getJobId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, JobPosting> jobMap = jobIds.isEmpty()
                ? Collections.emptyMap()
                : jobPostingRepository.findAllById(jobIds).stream()
                .collect(Collectors.toMap(JobPosting::getId, Function.identity()));

        // 3. Batch load related campaigns
        Set<Long> campaignIds = content.stream()
                .map(ReferralSubmissionEntity::getCampaignId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, ReferralCampaignEntity> campaignMap = campaignIds.isEmpty()
                ? Collections.emptyMap()
                : campaignRepository.findByIdInAndCompanyId(campaignIds, effectiveCompanyId).stream()
                .collect(Collectors.toMap(ReferralCampaignEntity::getId, Function.identity()));

        // 4. Batch load referrers & candidates
        Set<Long> userIds = new HashSet<>();
        for (ReferralSubmissionEntity sub : content) {
            if (sub.getReferrerUserId() != null) userIds.add(sub.getReferrerUserId());
            if (sub.getCandidateUserId() != null) userIds.add(sub.getCandidateUserId());
        }
        Map<Long, User> userMap = userIds.isEmpty()
                ? Collections.emptyMap()
                : userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<RecruiterReferralPipelineItemDto> dtoList = content.stream()
                .map(sub -> toItemDto(sub, appMap.get(sub.getJobApplicationId()), jobMap.get(sub.getJobId()),
                        campaignMap.get(sub.getCampaignId()), userMap.get(sub.getReferrerUserId()), userMap.get(sub.getCandidateUserId())))
                .collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, pagedSubmissions.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public RecruiterReferralPipelineDetailDto getPipelineDetail(Authentication authentication, Long companyId, Long submissionId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);
        log.info("Fetching referral pipeline detail for companyId={}, submissionId={}", effectiveCompanyId, submissionId);

        ReferralSubmissionEntity sub = submissionRepository.findByIdAndCompanyId(submissionId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with ID: " + submissionId));

        JobApplication app = sub.getJobApplicationId() != null
                ? jobApplicationRepository.findById(sub.getJobApplicationId()).orElse(null)
                : null;
        JobPosting job = sub.getJobId() != null
                ? jobPostingRepository.findById(sub.getJobId()).orElse(null)
                : null;
        ReferralCampaignEntity campaign = sub.getCampaignId() != null
                ? campaignRepository.findByIdAndCompanyId(sub.getCampaignId(), effectiveCompanyId).orElse(null)
                : null;
        User referrer = sub.getReferrerUserId() != null
                ? userRepository.findById(sub.getReferrerUserId()).orElse(null)
                : null;
        User candidateUser = sub.getCandidateUserId() != null
                ? userRepository.findById(sub.getCandidateUserId()).orElse(null)
                : null;

        RecruiterReferralPipelineItemDto itemDto = toItemDto(sub, app, job, campaign, referrer, candidateUser);
        List<ReferralPipelineTimelineEventDto> timeline = buildTimeline(sub, app);

        String assignedRecruiterName = null;
        if (app != null && app.getAssignedRecruiter() != null) {
            assignedRecruiterName = (app.getAssignedRecruiter().getFirstName() + " " + app.getAssignedRecruiter().getLastName()).trim();
        } else if (app != null && app.getAssignedRecruiterId() != null) {
            assignedRecruiterName = userRepository.findById(app.getAssignedRecruiterId())
                    .map(u -> (u.getFirstName() + " " + u.getLastName()).trim())
                    .orElse("Recruiter #" + app.getAssignedRecruiterId());
        }

        String assignedHiringManagerName = null;
        if (app != null && app.getAssignedHiringManager() != null) {
            assignedHiringManagerName = (app.getAssignedHiringManager().getFirstName() + " " + app.getAssignedHiringManager().getLastName()).trim();
        } else if (app != null && app.getAssignedHiringManagerId() != null) {
            assignedHiringManagerName = userRepository.findById(app.getAssignedHiringManagerId())
                    .map(u -> (u.getFirstName() + " " + u.getLastName()).trim())
                    .orElse("Hiring Manager #" + app.getAssignedHiringManagerId());
        }

        return RecruiterReferralPipelineDetailDto.builder()
                .referral(itemDto)
                .notes(sub.getNotes())
                .disqualificationReason(sub.getDisqualificationReason())
                .idempotencyKey(sub.getIdempotencyKey())
                .assignedRecruiterId(app != null ? app.getAssignedRecruiterId() : null)
                .assignedRecruiterName(assignedRecruiterName)
                .assignedHiringManagerId(app != null ? app.getAssignedHiringManagerId() : null)
                .assignedHiringManagerName(assignedHiringManagerName)
                .nextAction(app != null ? app.getNextAction() : null)
                .nextActionDueAt(app != null ? app.getNextActionDueAt() : null)
                .candidateTags(app != null ? app.getCandidateTags() : null)
                .timeline(timeline)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralPipelineTimelineEventDto> getPipelineTimeline(Authentication authentication, Long companyId, Long submissionId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);
        log.info("Fetching referral pipeline timeline for companyId={}, submissionId={}", effectiveCompanyId, submissionId);

        ReferralSubmissionEntity sub = submissionRepository.findByIdAndCompanyId(submissionId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with ID: " + submissionId));

        JobApplication app = sub.getJobApplicationId() != null
                ? jobApplicationRepository.findById(sub.getJobApplicationId()).orElse(null)
                : null;

        return buildTimeline(sub, app);
    }

    private List<ReferralPipelineTimelineEventDto> buildTimeline(ReferralSubmissionEntity sub, JobApplication app) {
        List<ReferralPipelineTimelineEventDto> events = new ArrayList<>();

        // 1. Initial Referral Submission Milestone
        events.add(ReferralPipelineTimelineEventDto.builder()
                .eventId("REF-SUBMIT-" + sub.getId())
                .sourceType("REFERRAL")
                .eventType("REFERRAL_SUBMITTED")
                .title("Referral Submitted")
                .description("Referral submitted for " + resolveCandidateName(sub, null))
                .actorUserId(sub.getReferrerUserId())
                .actorRole("REFERRER")
                .occurredAt(sub.getSubmittedAt() != null ? sub.getSubmittedAt() : sub.getCreatedAt())
                .metadata(Map.of("submissionId", sub.getId(), "jobId", sub.getJobId(), "campaignId", sub.getCampaignId()))
                .build());

        // 2. Authoritative Referral Lifecycle History
        List<ReferralLifecycleHistoryEntity> historyList = historyRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(sub.getId());
        for (ReferralLifecycleHistoryEntity h : historyList) {
            String title = "Referral State: " + getReferralStageLabel(h.getFromState()) + " -> " + getReferralStageLabel(h.getToState());
            String desc = h.getReason() != null && !h.getReason().isBlank()
                    ? h.getReason()
                    : "Referral status transitioned to " + getReferralStageLabel(h.getToState());

            events.add(ReferralPipelineTimelineEventDto.builder()
                    .eventId("REF-HIST-" + h.getId())
                    .sourceType("REFERRAL")
                    .eventType(h.getTransitionId() != null ? h.getTransitionId().name() : "LIFECYCLE_TRANSITION")
                    .title(title)
                    .description(desc)
                    .actorUserId(h.getActorUserId())
                    .actorRole(h.getActorRole() != null ? h.getActorRole() : "SYSTEM")
                    .occurredAt(h.getOccurredAt())
                    .metadata(Map.of("fromState", h.getFromState().name(), "toState", h.getToState().name()))
                    .build());
        }

        // 3. Application Recruitment Status History
        if (app != null) {
            List<ApplicationStatusHistory> appHistory = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId());
            for (ApplicationStatusHistory ash : appHistory) {
                String prevLabel = ash.getPreviousStatus() != null ? getApplicationStageLabel(ash.getPreviousStatus()) : "Applied";
                String newLabel = getApplicationStageLabel(ash.getNewStatus());
                String title = "Application Stage: " + prevLabel + " -> " + newLabel;
                String desc = ash.getReason() != null && !ash.getReason().isBlank()
                        ? ash.getReason()
                        : "Candidate application stage updated to " + newLabel;

                String actorName = null;
                if (ash.getChangedBy() != null) {
                    actorName = (ash.getChangedBy().getFirstName() + " " + ash.getChangedBy().getLastName()).trim();
                }

                events.add(ReferralPipelineTimelineEventDto.builder()
                        .eventId("APP-HIST-" + ash.getId())
                        .sourceType("APPLICATION")
                        .eventType("APPLICATION_STAGE_CHANGED")
                        .title(title)
                        .description(desc)
                        .actorUserId(ash.getChangedBy() != null ? ash.getChangedBy().getId() : null)
                        .actorName(actorName)
                        .actorRole(ash.getActorRole() != null ? ash.getActorRole() : "RECRUITER")
                        .occurredAt(ash.getChangedAt())
                        .metadata(Map.of("applicationId", app.getId(), "newStatus", ash.getNewStatus().name()))
                        .build());
            }
        }

        // Chronologically sort all events ascending (oldest to newest)
        events.sort(Comparator.comparing(ReferralPipelineTimelineEventDto::getOccurredAt, Comparator.nullsLast(Comparator.naturalOrder())));
        return events;
    }

    private RecruiterReferralPipelineItemDto toItemDto(
            ReferralSubmissionEntity sub,
            JobApplication app,
            JobPosting job,
            ReferralCampaignEntity campaign,
            User referrer,
            User candidateUser) {

        String candidateName = resolveCandidateName(sub, candidateUser);
        String referrerName = referrer != null ? (referrer.getFirstName() + " " + referrer.getLastName()).trim() : "Referrer #" + sub.getReferrerUserId();
        String referrerEmail = referrer != null ? referrer.getEmail() : null;

        String attentionType = determineAttentionType(sub, app);
        String attentionReason = determineAttentionReason(attentionType);
        boolean attentionRequired = attentionType != null;

        boolean isTerminal = sub.getLifecycleStatus().isTerminal() ||
                (app != null && (app.getStatus() == ApplicationStatus.REJECTED || app.getStatus() == ApplicationStatus.WITHDRAWN));
        boolean isHired = sub.getLifecycleStatus() == ReferralLifecycleState.COMPLETED ||
                (app != null && app.getStatus() == ApplicationStatus.HIRED);

        LocalDateTime latestUpdateAt = sub.getUpdatedAt() != null ? sub.getUpdatedAt() : sub.getSubmittedAt();
        if (app != null && app.getUpdatedAt() != null && app.getUpdatedAt().isAfter(latestUpdateAt)) {
            latestUpdateAt = app.getUpdatedAt();
        }

        return RecruiterReferralPipelineItemDto.builder()
                .submissionId(sub.getId())
                .companyId(sub.getCompanyId())
                .candidateUserId(sub.getCandidateUserId())
                .candidateName(candidateName)
                .candidateEmail(sub.getCandidateEmail())
                .candidatePhone(sub.getCandidatePhone())
                .jobId(sub.getJobId())
                .jobTitle(job != null ? job.getTitle() : "Job #" + sub.getJobId())
                .jobDepartment(job != null ? job.getDepartment() : null)
                .campaignId(sub.getCampaignId())
                .campaignCode(campaign != null ? campaign.getCampaignCode() : null)
                .campaignName(campaign != null ? campaign.getName() : "Campaign #" + sub.getCampaignId())
                .referrerUserId(sub.getReferrerUserId())
                .referrerName(referrerName)
                .referrerEmail(referrerEmail)
                .referralStatus(sub.getSubmissionStatus())
                .lifecycleStatus(sub.getLifecycleStatus())
                .referralStageLabel(getReferralStageLabel(sub.getLifecycleStatus()))
                .eligibilityStatus(sub.getEligibilityStatus())
                .jobApplicationId(sub.getJobApplicationId())
                .applicationStatus(app != null ? app.getStatus() : null)
                .applicationStageLabel(app != null ? getApplicationStageLabel(app.getStatus()) : "Not Applied")
                .submittedAt(sub.getSubmittedAt())
                .reviewedAt(sub.getReviewedAt())
                .updatedAt(sub.getUpdatedAt())
                .latestUpdateAt(latestUpdateAt)
                .isTerminal(isTerminal)
                .isHired(isHired)
                .attentionRequired(attentionRequired)
                .attentionReason(attentionReason)
                .attentionType(attentionType)
                .build();
    }

    private String resolveCandidateName(ReferralSubmissionEntity sub, User candidateUser) {
        if (sub.getCandidateFirstName() != null || sub.getCandidateLastName() != null) {
            String first = sub.getCandidateFirstName() != null ? sub.getCandidateFirstName() : "";
            String last = sub.getCandidateLastName() != null ? sub.getCandidateLastName() : "";
            String full = (first + " " + last).trim();
            if (!full.isEmpty()) return full;
        }
        if (candidateUser != null) {
            return (candidateUser.getFirstName() + " " + candidateUser.getLastName()).trim();
        }
        return sub.getCandidateEmail() != null ? sub.getCandidateEmail() : "Referred Candidate";
    }

    private String determineAttentionType(ReferralSubmissionEntity sub, JobApplication app) {
        if (sub == null) return null;

        // 1. Explicit review required
        if (sub.getLifecycleStatus() == ReferralLifecycleState.REQUIRES_REVIEW) {
            return "REQUIRES_REVIEW";
        }

        // 2. Active referral without application linked
        if (!sub.getLifecycleStatus().isTerminal()
                && sub.getLifecycleStatus() != ReferralLifecycleState.COMPLETED
                && sub.getJobApplicationId() == null) {
            return "UNLINKED_APPLICATION";
        }

        // 3. Waiting for candidate action
        if (sub.getLifecycleStatus() == ReferralLifecycleState.PENDING_CANDIDATE_ACTION) {
            return "PENDING_CANDIDATE";
        }

        // 4. Stale progress > 14 days without activity
        if (!sub.getLifecycleStatus().isTerminal() && sub.getLifecycleStatus() != ReferralLifecycleState.COMPLETED) {
            LocalDateTime latest = sub.getUpdatedAt() != null ? sub.getUpdatedAt() : sub.getSubmittedAt();
            if (app != null && app.getUpdatedAt() != null && app.getUpdatedAt().isAfter(latest)) {
                latest = app.getUpdatedAt();
            }
            if (latest != null && latest.isBefore(LocalDateTime.now().minusDays(14))) {
                return "STALE_PROGRESS";
            }
        }

        return null;
    }

    private String determineAttentionReason(String attentionType) {
        if (attentionType == null) return null;
        return switch (attentionType) {
            case "REQUIRES_REVIEW" -> "Requires recruiter review";
            case "UNLINKED_APPLICATION" -> "No job application linked yet";
            case "PENDING_CANDIDATE" -> "Awaiting candidate acceptance";
            case "STALE_PROGRESS" -> "No progress update for over 14 days";
            default -> "Attention required";
        };
    }

    private String determineStageGroup(ReferralSubmissionEntity sub, JobApplication app) {
        if (sub == null) return "UNKNOWN";
        ReferralLifecycleState state = sub.getLifecycleStatus();
        ApplicationStatus appStatus = app != null ? app.getStatus() : null;

        if (state == ReferralLifecycleState.COMPLETED || appStatus == ApplicationStatus.HIRED) {
            return "HIRED";
        }

        if (state.isTerminal() || (appStatus != null && (appStatus == ApplicationStatus.REJECTED || appStatus == ApplicationStatus.WITHDRAWN))) {
            return "CLOSED_INACTIVE";
        }

        if (state == ReferralLifecycleState.SUBMITTED
                || state == ReferralLifecycleState.PENDING_CANDIDATE_ACTION
                || state == ReferralLifecycleState.REQUIRES_REVIEW) {
            return "AWAITING_REVIEW";
        }

        return "IN_EVALUATION";
    }

    private String getReferralStageLabel(ReferralLifecycleState state) {
        if (state == null) return "Unknown";
        return switch (state) {
            case DRAFT -> "Draft";
            case SUBMITTED -> "Submitted";
            case PENDING_CANDIDATE_ACTION -> "Pending Candidate";
            case CANDIDATE_ACCEPTED -> "Candidate Accepted";
            case ELIGIBILITY_PENDING -> "Eligibility Pending";
            case ELIGIBLE -> "Eligible";
            case APPLICATION_LINKED -> "Application Linked";
            case IN_RECRUITMENT -> "In Recruitment";
            case REQUIRES_REVIEW -> "Needs Review";
            case COMPLETED -> "Completed";
            case DISQUALIFIED -> "Disqualified";
            case EXPIRED -> "Expired";
            case CANCELLED -> "Cancelled";
        };
    }

    private String getApplicationStageLabel(ApplicationStatus status) {
        if (status == null) return "Not Applied";
        return switch (status) {
            case APPLIED -> "Applied";
            case SCREENING -> "Screening";
            case SHORTLISTED -> "Shortlisted";
            case INTERVIEW -> "Interview";
            case OFFER -> "Offer Extended";
            case HIRED -> "Hired";
            case REJECTED -> "Rejected";
            case WITHDRAWN -> "Withdrawn";
        };
    }

    private Specification<ReferralSubmissionEntity> buildPipelineSpecification(
            Long companyId,
            String search,
            Long jobId,
            Long campaignId,
            String stage,
            Boolean attentionOnly) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory Company Tenant Isolation
            predicates.add(cb.equal(root.get("companyId"), companyId));

            // 2. Specific Job Filter
            if (jobId != null) {
                predicates.add(cb.equal(root.get("jobId"), jobId));
            }

            // 3. Specific Campaign Filter
            if (campaignId != null) {
                predicates.add(cb.equal(root.get("campaignId"), campaignId));
            }

            // 4. Keyword Search Filter
            if (search != null && !search.trim().isEmpty()) {
                String term = "%" + search.trim().toLowerCase() + "%";
                Predicate searchPred = cb.or(
                        cb.like(cb.lower(root.get("candidateEmail")), term),
                        cb.like(cb.lower(root.get("candidateFirstName")), term),
                        cb.like(cb.lower(root.get("candidateLastName")), term),
                        cb.like(cb.lower(root.get("candidatePhone")), term)
                );
                try {
                    Long searchId = Long.parseLong(search.trim());
                    searchPred = cb.or(searchPred, cb.equal(root.get("id"), searchId));
                } catch (NumberFormatException ignored) {}
                predicates.add(searchPred);
            }

            // 5. Stage Filter Tab
            if (stage != null && !stage.trim().isEmpty() && !stage.equalsIgnoreCase("ALL")) {
                String stageUpper = stage.trim().toUpperCase();
                switch (stageUpper) {
                    case "AWAITING_REVIEW" -> predicates.add(root.get("lifecycleStatus").in(
                            ReferralLifecycleState.SUBMITTED,
                            ReferralLifecycleState.PENDING_CANDIDATE_ACTION,
                            ReferralLifecycleState.REQUIRES_REVIEW
                    ));
                    case "IN_EVALUATION" -> predicates.add(root.get("lifecycleStatus").in(
                            ReferralLifecycleState.CANDIDATE_ACCEPTED,
                            ReferralLifecycleState.ELIGIBILITY_PENDING,
                            ReferralLifecycleState.ELIGIBLE,
                            ReferralLifecycleState.APPLICATION_LINKED,
                            ReferralLifecycleState.IN_RECRUITMENT
                    ));
                    case "HIRED" -> predicates.add(cb.equal(root.get("lifecycleStatus"), ReferralLifecycleState.COMPLETED));
                    case "CLOSED_INACTIVE" -> predicates.add(root.get("lifecycleStatus").in(
                            ReferralLifecycleState.DISQUALIFIED,
                            ReferralLifecycleState.EXPIRED,
                            ReferralLifecycleState.CANCELLED
                    ));
                    case "ATTENTION_REQUIRED" -> {
                        LocalDateTime fourteenDaysAgo = LocalDateTime.now().minusDays(14);
                        Predicate requiresReview = cb.equal(root.get("lifecycleStatus"), ReferralLifecycleState.REQUIRES_REVIEW);
                        Predicate pendingCandidate = cb.equal(root.get("lifecycleStatus"), ReferralLifecycleState.PENDING_CANDIDATE_ACTION);
                        Predicate unlinkedActive = cb.and(
                                cb.isNull(root.get("jobApplicationId")),
                                root.get("lifecycleStatus").in(
                                        ReferralLifecycleState.DRAFT,
                                        ReferralLifecycleState.SUBMITTED,
                                        ReferralLifecycleState.CANDIDATE_ACCEPTED,
                                        ReferralLifecycleState.ELIGIBILITY_PENDING,
                                        ReferralLifecycleState.ELIGIBLE,
                                        ReferralLifecycleState.APPLICATION_LINKED,
                                        ReferralLifecycleState.IN_RECRUITMENT
                                )
                        );
                        Predicate staleActive = cb.and(
                                root.get("lifecycleStatus").in(
                                        ReferralLifecycleState.SUBMITTED,
                                        ReferralLifecycleState.CANDIDATE_ACCEPTED,
                                        ReferralLifecycleState.ELIGIBILITY_PENDING,
                                        ReferralLifecycleState.ELIGIBLE,
                                        ReferralLifecycleState.APPLICATION_LINKED,
                                        ReferralLifecycleState.IN_RECRUITMENT
                                ),
                                cb.lessThan(root.get("updatedAt"), fourteenDaysAgo)
                        );
                        predicates.add(cb.or(requiresReview, pendingCandidate, unlinkedActive, staleActive));
                    }
                }
            }

            // 6. Attention Only Flag
            if (Boolean.TRUE.equals(attentionOnly) && (stage == null || !stage.equalsIgnoreCase("ATTENTION_REQUIRED"))) {
                LocalDateTime fourteenDaysAgo = LocalDateTime.now().minusDays(14);
                Predicate requiresReview = cb.equal(root.get("lifecycleStatus"), ReferralLifecycleState.REQUIRES_REVIEW);
                Predicate pendingCandidate = cb.equal(root.get("lifecycleStatus"), ReferralLifecycleState.PENDING_CANDIDATE_ACTION);
                Predicate unlinkedActive = cb.and(
                        cb.isNull(root.get("jobApplicationId")),
                        root.get("lifecycleStatus").in(
                                ReferralLifecycleState.DRAFT,
                                ReferralLifecycleState.SUBMITTED,
                                ReferralLifecycleState.CANDIDATE_ACCEPTED,
                                ReferralLifecycleState.ELIGIBILITY_PENDING,
                                ReferralLifecycleState.ELIGIBLE,
                                ReferralLifecycleState.APPLICATION_LINKED,
                                ReferralLifecycleState.IN_RECRUITMENT
                        )
                );
                Predicate staleActive = cb.and(
                        root.get("lifecycleStatus").in(
                                ReferralLifecycleState.SUBMITTED,
                                ReferralLifecycleState.CANDIDATE_ACCEPTED,
                                ReferralLifecycleState.ELIGIBILITY_PENDING,
                                ReferralLifecycleState.ELIGIBLE,
                                ReferralLifecycleState.APPLICATION_LINKED,
                                ReferralLifecycleState.IN_RECRUITMENT
                        ),
                        cb.lessThan(root.get("updatedAt"), fourteenDaysAgo)
                );
                predicates.add(cb.or(requiresReview, pendingCandidate, unlinkedActive, staleActive));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin targeting referral pipeline",
                        Map.of("companyId", "Must provide target companyId")
                );
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "No active company tenant context found"
            );
        }

        if (!isPlatformAdmin) {
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            if (permission != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId
                );
            }
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ReferralAccessDeniedException(
                    "REF-AUTH-002",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Valid authenticated user session required"
            );
        }
        return principal;
    }
}
