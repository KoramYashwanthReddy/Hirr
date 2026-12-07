package com.hyrrapp.modules.application.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.*;
import com.hyrrapp.modules.application.repository.*;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.service.RecruitmentPipelineService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentPipelineServiceImpl implements RecruitmentPipelineService {

    private final JobApplicationRepository jobApplicationRepository;
    private final RecruitmentStageRepository recruitmentStageRepository;
    private final CandidateEvaluationRepository candidateEvaluationRepository;
    private final ApplicationAssignmentHistoryRepository assignmentHistoryRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final InterviewRepository interviewRepository;
    private final ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;
    private final ObjectProvider<CacheManager> cacheManagerProvider;
    private final ObjectMapper objectMapper;

    private static final ApplicationStatusConverter STATUS_CONVERTER = new ApplicationStatusConverter();

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine applicationLifecycleEngine;

    public void setApplicationLifecycleEngine(com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine engine) {
        this.applicationLifecycleEngine = engine;
    }

    @Override
    @Transactional(readOnly = true)
    public PipelineBoardResponse getPipelineBoard(Long companyId, Long jobId, Long assignedRecruiterId, String search, String userEmail) {
        return getPipelineBoard(companyId, jobId, assignedRecruiterId, null, null, null, search, userEmail);
    }

    @Override
    @Transactional(readOnly = true)
    public PipelineBoardResponse getPipelineBoard(Long companyId, Long jobId, Long assignedRecruiterId, Long assignedHiringManagerId, String tag, Boolean overdueOnly, String search, String userEmail) {
        return getPipelineBoard(companyId, jobId, assignedRecruiterId, assignedHiringManagerId, tag, overdueOnly,
                search, 0, 50, userEmail);
    }

    @Override
    @Transactional(readOnly = true)
    public PipelineBoardResponse getPipelineBoard(Long companyId, Long jobId, Long assignedRecruiterId,
                                                  Long assignedHiringManagerId, String tag, Boolean overdueOnly,
                                                  String search, int page, int size, String userEmail) {
        User user = resolveUser(userEmail);
        Long targetCompanyId = resolveCompanyId(user, companyId);
        if (jobId != null) {
            Long jobCompanyId = applicationRecruiterAuthorization.resolveJobCompanyId(jobId, targetCompanyId);
            if (!Objects.equals(jobCompanyId, targetCompanyId)) {
                throw new AccessDeniedException("Job does not belong to the requested company");
            }
        }
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userEmail, "VIEW_PIPELINE");
        Long recruiterScope = applicationRecruiterAuthorization.assignedRecruiterScope(targetCompanyId, userEmail);

        Company company = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + targetCompanyId));

        // 1. Resolve configured recruitment stages for company
        List<RecruitmentStage> stages = recruitmentStageRepository.resolveStagesForCompany(targetCompanyId);
        if (stages.isEmpty()) {
            stages = recruitmentStageRepository.findByCompanyIdIsNullAndIsActiveTrueOrderByDisplayOrderAsc();
        }
        if (stages.isEmpty()) {
            stages = initializeDefaultStages();
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String normalizedSearch = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String normalizedTag = tag == null ? "" : tag.trim().toLowerCase(Locale.ROOT);
        String searchPattern = "%" + escapeLike(normalizedSearch) + "%";
        String tagPattern = "%" + escapeLike(normalizedTag) + "%";
        LocalDateTime now = LocalDateTime.now();

        Specification<JobApplication> filters = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (jobId != null) predicates.add(cb.equal(root.get("jobId"), jobId));
            else predicates.add(cb.equal(root.get("companyId"), targetCompanyId));
            if (recruiterScope != null) predicates.add(cb.equal(root.get("assignedRecruiterId"), recruiterScope));
            if (assignedRecruiterId != null) predicates.add(cb.equal(root.get("assignedRecruiterId"), assignedRecruiterId));
            if (assignedHiringManagerId != null) predicates.add(cb.equal(root.get("assignedHiringManagerId"), assignedHiringManagerId));
            if (!normalizedTag.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("candidateTags")), tagPattern, '\\'));
            }
            if (Boolean.TRUE.equals(overdueOnly)) {
                predicates.add(cb.lessThan(root.get("nextActionDueAt"), now));
                predicates.add(cb.isNotNull(root.get("nextActionDueAt")));
            }
            if (!normalizedSearch.isBlank()) {
                var userJoin = root.join("user", JoinType.LEFT);
                predicates.add(cb.or(
                        cb.like(cb.lower(userJoin.get("name")), searchPattern, '\\'),
                        cb.like(cb.lower(userJoin.get("email")), searchPattern, '\\'),
                        cb.like(cb.lower(root.get("jobTitle")), searchPattern, '\\'),
                        cb.like(root.get("id").as(String.class), searchPattern, '\\')));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<JobApplication> applicationsPage = jobApplicationRepository.findAll(
                filters, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        List<JobApplication> applications = applicationsPage.getContent();

        applications.forEach(application -> {
            Long applicationCompanyId = applicationRecruiterAuthorization.authorizeApplication(
                    application, userEmail, "VIEW_PIPELINE");
            if (!Objects.equals(applicationCompanyId, targetCompanyId)) {
                throw new AccessDeniedException("Application does not belong to the requested company");
            }
        });

        // 4. Batch resolve interview statuses and evaluation statistics
        Map<Long, List<Interview>> interviewMap = new HashMap<>();
        Map<Long, List<CandidateEvaluation>> evalMap = new HashMap<>();
        if (!applications.isEmpty()) {
            List<Long> appIds = applications.stream().map(JobApplication::getId).filter(Objects::nonNull).toList();
            if (!appIds.isEmpty()) {
                interviewMap = interviewRepository.findByApplicationIdInOrderByScheduledAtAsc(appIds).stream()
                        .collect(Collectors.groupingBy(i -> i.getApplicationId() != null ? i.getApplicationId() : (i.getApplication() != null ? i.getApplication().getId() : 0L)));

                evalMap = candidateEvaluationRepository.findByApplicationIdInOrderByCreatedAtDesc(appIds).stream()
                        .collect(Collectors.groupingBy(e -> e.getApplication() != null ? e.getApplication().getId() : 0L));
            }
        }

        // 5. Build candidate cards and stage columns
        List<PipelineCandidateCardDto> allCards = new ArrayList<>();
        Map<String, List<PipelineCandidateCardDto>> groupedByStage = new HashMap<>();
        for (RecruitmentStage st : stages) {
            groupedByStage.put(st.getStageCode().toUpperCase(), new ArrayList<>());
        }
        Map<String, Long> totalByStage = new LinkedHashMap<>();
        long totalApplications = jobApplicationRepository.count(filters);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            Specification<JobApplication> stageFilter = filters.and((root, query, cb) -> status == ApplicationStatus.APPLIED
                    ? cb.or(cb.equal(root.get("status"), status), cb.isNull(root.get("status")))
                    : cb.equal(root.get("status"), status));
            totalByStage.put(status.name(), jobApplicationRepository.count(stageFilter));
        }

        for (JobApplication app : applications) {
            PipelineCandidateCardDto card = toCandidateCard(app, interviewMap.get(app.getId()), evalMap.get(app.getId()));
            allCards.add(card);

            String stKey = app.getStatus() != null ? app.getStatus().name() : "APPLIED";
            groupedByStage.computeIfAbsent(stKey, k -> new ArrayList<>()).add(card);
        }

        List<PipelineStageColumnDto> columns = new ArrayList<>();
        Map<String, Long> summary = new LinkedHashMap<>();
        for (RecruitmentStage st : stages) {
            String code = st.getStageCode().toUpperCase();
            List<PipelineCandidateCardDto> colCards = groupedByStage.getOrDefault(code, Collections.emptyList());
            columns.add(PipelineStageColumnDto.builder()
                    .stageCode(code)
                    .stageName(st.getStageName())
                    .colorCode(st.getColorCode())
                    .isTerminal(st.getIsTerminal())
                    .displayOrder(st.getDisplayOrder())
                    .count(Math.toIntExact(totalByStage.getOrDefault(code, 0L)))
                    .applications(colCards)
                    .build());
            summary.put(code, totalByStage.getOrDefault(code, 0L));
        }

        List<String> stageNames = stages.stream().map(RecruitmentStage::getStageName).toList();

        return PipelineBoardResponse.builder()
                .companyId(targetCompanyId)
                .companyName(company.getName())
                .jobId(jobId)
                .jobTitle(jobId != null ? jobPostingRepository.findById(jobId).map(JobPosting::getTitle).orElse(null) : null)
                .totalApplications(totalApplications)
                .page(safePage)
                .pageSize(safeSize)
                .totalPages(applicationsPage.getTotalPages())
                .hasNext(applicationsPage.hasNext())
                .stages(stageNames)
                .candidates(allCards)
                .columns(columns)
                .summary(summary)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentStageDto> getStagesForCompany(Long companyId, String userEmail) {
        User user = resolveUser(userEmail);
        Long targetCompanyId = resolveCompanyId(user, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userEmail, "VIEW_PIPELINE");

        List<RecruitmentStage> stages = recruitmentStageRepository.resolveStagesForCompany(targetCompanyId);
        if (stages.isEmpty()) {
            stages = recruitmentStageRepository.findByCompanyIdIsNullAndIsActiveTrueOrderByDisplayOrderAsc();
        }
        if (stages.isEmpty()) {
            stages = initializeDefaultStages();
        }
        return stages.stream().map(RecruitmentStageDto::fromEntity).toList();
    }

    @Override
    @Transactional
    public RecruitmentStageDto configureStage(Long companyId, RecruitmentStageDto dto, String userEmail) {
        User user = resolveUser(userEmail);
        Long targetCompanyId = resolveCompanyId(user, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userEmail, "CONFIGURE_PIPELINE");

        if (dto != null && dto.getJobId() != null) {
            Long jobCompanyId = applicationRecruiterAuthorization.resolveJobCompanyId(dto.getJobId(), targetCompanyId);
            if (!Objects.equals(jobCompanyId, targetCompanyId)) {
                throw new AccessDeniedException("Job does not belong to the requested company");
            }
        }

        if (dto == null || dto.getStageCode() == null || dto.getStageCode().isBlank()) {
            throw new BadRequestException("Stage code is required");
        }
        if (dto.getStageName() == null || dto.getStageName().isBlank()) {
            throw new BadRequestException("Stage name is required");
        }

        String code = dto.getStageCode().trim().toUpperCase();
        RecruitmentStage stage = recruitmentStageRepository.findByCompanyIdAndStageCode(targetCompanyId, code)
                .orElse(null);

        if (stage == null) {
            stage = RecruitmentStage.builder()
                    .companyId(targetCompanyId)
                    .jobId(dto.getJobId())
                    .stageCode(code)
                    .stageName(dto.getStageName().trim())
                    .description(dto.getDescription())
                    .displayOrder(dto.getDisplayOrder() != null ? dto.getDisplayOrder() : 0)
                    .isActive(dto.getIsActive() != null ? dto.getIsActive() : true)
                    .isTerminal(dto.getIsTerminal() != null ? dto.getIsTerminal() : false)
                    .colorCode(dto.getColorCode() != null ? dto.getColorCode() : "#4F46E5")
                    .build();
        } else {
            stage.setStageName(dto.getStageName().trim());
            if (dto.getDescription() != null) stage.setDescription(dto.getDescription());
            if (dto.getDisplayOrder() != null) stage.setDisplayOrder(dto.getDisplayOrder());
            if (dto.getIsActive() != null) stage.setIsActive(dto.getIsActive());
            if (dto.getIsTerminal() != null) stage.setIsTerminal(dto.getIsTerminal());
            if (dto.getColorCode() != null) stage.setColorCode(dto.getColorCode());
        }

        RecruitmentStage saved = recruitmentStageRepository.save(stage);
        evictPipelineCaches(targetCompanyId);
        return RecruitmentStageDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobApplicationResponse moveApplicationStage(Long applicationId, PipelineStageMoveRequest request, String userEmail) {
        if (request == null || request.getToStage() == null || request.getToStage().isBlank()) {
            throw new BadRequestException("Target stage is required");
        }

        Long appId = applicationId != null ? applicationId : request.getApplicationId();
        if (appId == null) {
            throw new BadRequestException("Application ID is required");
        }

        User user = resolveUser(userEmail);
        JobApplication application = jobApplicationRepository.findById(appId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found with ID: " + appId));

        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "MOVE_APPLICATION_STAGE");

        // Validate Optimistic Concurrency if caller provided expected version
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(application.getVersion())) {
            throw new org.springframework.dao.OptimisticLockingFailureException("Application has been concurrently modified. Please refresh and retry.");
        }

        ApplicationStatus currentStatus = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        ApplicationStatus targetStatus = STATUS_CONVERTER.convertToEntityAttribute(request.getToStage());
        if (targetStatus == null) {
            throw new BadRequestException("Invalid or unrecognized recruitment stage: " + request.getToStage());
        }

        // Idempotency: If already in target status, return cleanly
        if (currentStatus == targetStatus) {
            return JobApplicationResponse.fromEntity(application);
        }

        if (applicationLifecycleEngine != null) {
            com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand cmd =
                    com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand.builder()
                            .applicationId(appId)
                            .targetStatus(targetStatus)
                            .reason(request.getReason())
                            .notes(request.getNotes())
                            .expectedVersion(request.getExpectedVersion())
                            .actorEmail(userEmail)
                            .build();
            return applicationLifecycleEngine.executeTransition(cmd);
        }

        // Validate State Machine Invariants
        validateStageTransition(currentStatus, targetStatus, request.getReason());

        // Update application
        application.setStatus(targetStatus);
        if (targetStatus == ApplicationStatus.REJECTED && request.getReason() != null) {
            application.setRejectionReason(request.getReason());
        }

        JobApplication saved = jobApplicationRepository.save(application);

        // Record Audit History
        String auditReason = request.getReason() != null ? request.getReason() : "Moved to " + targetStatus.name() + " via Recruitment Pipeline";
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            auditReason += " | Note: " + request.getNotes();
        }
        if (auditReason.length() > 500) {
            auditReason = auditReason.substring(0, 497) + "...";
        }

        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .application(saved)
                .previousStatus(currentStatus)
                .newStatus(targetStatus)
                .changedBy(user)
                .actorRole("RECRUITER")
                .reason(auditReason)
                .changedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);

        // Record Transactional Outbox Event
        recordOutboxEvent("recruitment_pipeline.stage_changed", String.valueOf(saved.getId()), targetCompanyId, Map.of(
                "applicationId", saved.getId(),
                "jobId", saved.getJobId() != null ? saved.getJobId() : 0L,
                "companyId", targetCompanyId,
                "candidateId", saved.getUser() != null ? saved.getUser().getId() : 0L,
                "fromStage", currentStatus.name(),
                "toStage", targetStatus.name(),
                "changedBy", user.getEmail(),
                "reason", request.getReason() != null ? request.getReason() : "",
                "timestamp", LocalDateTime.now().toString()
        ));

        if (targetStatus == ApplicationStatus.SHORTLISTED) {
            recordOutboxEvent("recruitment_pipeline.candidate_shortlisted", String.valueOf(saved.getId()), targetCompanyId, Map.of(
                    "applicationId", saved.getId(),
                    "jobId", saved.getJobId() != null ? saved.getJobId() : 0L,
                    "companyId", targetCompanyId,
                    "candidateId", saved.getUser() != null ? saved.getUser().getId() : 0L,
                    "shortlistedBy", user.getEmail(),
                    "timestamp", LocalDateTime.now().toString()
            ));
        }

        evictPipelineCaches(targetCompanyId);
        log.info("Recruiter {} transitioned application ID {} from {} to {}", user.getEmail(), saved.getId(), currentStatus, targetStatus);
        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobApplicationResponse assignRecruiter(Long applicationId, RecruiterAssignmentRequest request, String userEmail) {
        if (request == null || request.getRecruiterUserId() == null) {
            throw new BadRequestException("Recruiter user ID is required for assignment");
        }

        User actor = resolveUser(userEmail);
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found with ID: " + applicationId));

        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "ASSIGN_RECRUITER");

        User assignee = userRepository.findById(request.getRecruiterUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found with ID: " + request.getRecruiterUserId()));

        if (!assignee.isEnabled()) {
            throw new BadRequestException("Cannot assign application to an inactive user account");
        }

        // Validate that assignee is an authorized member of the company
        boolean isAuthorizedMember = validateRecruiterCompanyMembership(assignee, targetCompanyId);
        if (!isAuthorizedMember) {
            throw new BadRequestException("User " + assignee.getEmail() + " is not an authorized recruiter or member of company ID " + targetCompanyId);
        }

        Long prevRecruiterId = application.getAssignedRecruiterId();
        application.setAssignedRecruiterId(assignee.getId());
        application.setAssignedAt(LocalDateTime.now());
        application.setAssignedByUserId(actor.getId());

        JobApplication saved = jobApplicationRepository.save(application);

        // Record Assignment History
        ApplicationAssignmentHistory assignHistory = ApplicationAssignmentHistory.builder()
                .application(saved)
                .assignedRecruiterId(assignee.getId())
                .previousRecruiterId(prevRecruiterId)
                .assignedBy(actor)
                .assignedAt(LocalDateTime.now())
                .notes(request.getNotes())
                .build();
        assignmentHistoryRepository.save(assignHistory);

        // Record Outbox Event
        recordOutboxEvent("recruitment_pipeline.recruiter_assigned", String.valueOf(saved.getId()), targetCompanyId, Map.of(
                "applicationId", saved.getId(),
                "assignedRecruiterId", assignee.getId(),
                "assignedRecruiterEmail", assignee.getEmail(),
                "assignedBy", actor.getEmail(),
                "companyId", targetCompanyId,
                "timestamp", LocalDateTime.now().toString()
        ));

        evictPipelineCaches(targetCompanyId);
        log.info("Application ID {} assigned to recruiter {} by {}", saved.getId(), assignee.getEmail(), actor.getEmail());
        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobApplicationResponse unassignRecruiter(Long applicationId, String notes, String userEmail) {
        User actor = resolveUser(userEmail);
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found with ID: " + applicationId));

        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "ASSIGN_RECRUITER");

        Long prevRecruiterId = application.getAssignedRecruiterId();
        if (prevRecruiterId == null) {
            return JobApplicationResponse.fromEntity(application);
        }

        application.setAssignedRecruiterId(null);
        application.setAssignedAt(null);
        application.setAssignedByUserId(actor.getId());

        JobApplication saved = jobApplicationRepository.save(application);

        ApplicationAssignmentHistory assignHistory = ApplicationAssignmentHistory.builder()
                .application(saved)
                .assignedRecruiterId(null)
                .previousRecruiterId(prevRecruiterId)
                .assignedBy(actor)
                .assignedAt(LocalDateTime.now())
                .notes(notes != null ? notes : "Unassigned recruiter")
                .build();
        assignmentHistoryRepository.save(assignHistory);

        recordOutboxEvent("recruitment_pipeline.recruiter_unassigned", String.valueOf(saved.getId()), targetCompanyId, Map.of(
                "applicationId", saved.getId(),
                "previousRecruiterId", prevRecruiterId,
                "unassignedBy", actor.getEmail(),
                "companyId", targetCompanyId,
                "timestamp", LocalDateTime.now().toString()
        ));

        evictPipelineCaches(targetCompanyId);
        log.info("Application ID {} unassigned from recruiter by {}", saved.getId(), actor.getEmail());
        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public CandidateEvaluationResponse addEvaluation(Long applicationId, CandidateEvaluationRequest request, String userEmail) {
        if (request == null) {
            throw new BadRequestException("Evaluation payload is required");
        }

        User reviewer = resolveUser(userEmail);
        // Candidate role cannot evaluate
        if (reviewer.getRole() == Role.USER) {
            throw new AccessDeniedException("Candidates are not permitted to create recruiter evaluations");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found with ID: " + applicationId));

        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "EVALUATE_CANDIDATE");

        String stage = request.getStage() != null && !request.getStage().isBlank()
                ? request.getStage()
                : (application.getStatus() != null ? application.getStatus().name() : "SCREENING");

        CandidateEvaluation eval = CandidateEvaluation.builder()
                .application(application)
                .reviewer(reviewer)
                .reviewerName(reviewer.getName() != null ? reviewer.getName() : reviewer.getEmail())
                .reviewerEmail(reviewer.getEmail())
                .stage(stage)
                .rating(request.getRating())
                .recommendation(request.getRecommendation())
                .summaryNotes(request.getSummaryNotes())
                .technicalScore(request.getTechnicalScore())
                .culturalScore(request.getCulturalScore())
                .strengths(request.getStrengths())
                .weaknesses(request.getWeaknesses())
                .isConfidential(true)
                .build();

        CandidateEvaluation saved = candidateEvaluationRepository.save(eval);

        recordOutboxEvent("recruitment_pipeline.evaluation_submitted", String.valueOf(saved.getId()), targetCompanyId, Map.of(
                "evaluationId", saved.getId(),
                "applicationId", application.getId(),
                "reviewerId", reviewer.getId(),
                "stage", stage,
                "rating", saved.getRating() != null ? saved.getRating() : 0,
                "recommendation", saved.getRecommendation() != null ? saved.getRecommendation() : "",
                "timestamp", LocalDateTime.now().toString()
        ));

        evictPipelineCaches(targetCompanyId);
        log.info("Reviewer {} submitted evaluation ID {} for application ID {}", reviewer.getEmail(), saved.getId(), application.getId());
        return CandidateEvaluationResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateEvaluationResponse> getEvaluations(Long applicationId, String userEmail) {
        User user = resolveUser(userEmail);
        if (user.getRole() == Role.USER) {
            throw new AccessDeniedException("Candidates cannot view confidential evaluation records");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found with ID: " + applicationId));

        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "VIEW_EVALUATIONS");

        List<CandidateEvaluation> evals = candidateEvaluationRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);
        return evals.stream().map(CandidateEvaluationResponse::fromEntity).toList();
    }

    @Override
    @Transactional
    public CandidateEvaluationResponse updateEvaluation(Long evaluationId, CandidateEvaluationRequest request, String userEmail) {
        User user = resolveUser(userEmail);
        CandidateEvaluation eval = candidateEvaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate evaluation not found with ID: " + evaluationId));

        if (!eval.getReviewer().getId().equals(user.getId()) && user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("You are not authorized to update another reviewer's evaluation");
        }

        if (request.getRating() != null) eval.setRating(request.getRating());
        if (request.getRecommendation() != null) eval.setRecommendation(request.getRecommendation());
        if (request.getSummaryNotes() != null) eval.setSummaryNotes(request.getSummaryNotes());
        if (request.getTechnicalScore() != null) eval.setTechnicalScore(request.getTechnicalScore());
        if (request.getCulturalScore() != null) eval.setCulturalScore(request.getCulturalScore());
        if (request.getStrengths() != null) eval.setStrengths(request.getStrengths());
        if (request.getWeaknesses() != null) eval.setWeaknesses(request.getWeaknesses());

        CandidateEvaluation saved = candidateEvaluationRepository.save(eval);
        return CandidateEvaluationResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getLegacyPipelineStats(Long explicitCompanyId, String userEmail) {
        User user = resolveUser(userEmail);
        Long targetCompanyId = resolveCompanyId(user, explicitCompanyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userEmail, "VIEW_PIPELINE");

        Company company = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + targetCompanyId));
        Map<String, Object> pipeline = new LinkedHashMap<>();
        long total = 0;
        long applied = 0;
        long screening = 0;
        long shortlisted = 0;
        long interviews = 0;
        long offers = 0;
        long hired = 0;
        long rejected = 0;
        long withdrawn = 0;

        total = jobApplicationRepository.countByCompanyId(targetCompanyId);
        applied = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.APPLIED);
        screening = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.SCREENING);
        shortlisted = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.SHORTLISTED);
        interviews = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.INTERVIEW);
        offers = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.OFFER);
        hired = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.HIRED);
        rejected = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.REJECTED);
        withdrawn = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.WITHDRAWN);

        long activeReview = applied + screening + shortlisted;
        double acceptanceRate = total > 0 ? (double) (offers + hired) / total * 100.0 : 0.0;

        pipeline.put("total", total);
        pipeline.put("applied", applied);
        pipeline.put("new", applied);
        pipeline.put("screening", screening);
        pipeline.put("shortlisted", shortlisted);
        pipeline.put("interviews", interviews);
        pipeline.put("offers", offers + hired);
        pipeline.put("activeReview", activeReview);
        pipeline.put("offerAcceptanceRate", Math.round(acceptanceRate * 10.0) / 10.0);

        for (ApplicationStatus status : ApplicationStatus.values()) {
            pipeline.put(status.name(), jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, status));
        }
        return pipeline;
    }

    private PipelineCandidateCardDto toCandidateCard(JobApplication app, List<Interview> interviews, List<CandidateEvaluation> evaluations) {
        String candName = "Candidate #" + app.getId();
        String candEmail = "candidate@example.com";
        Long candId = null;
        if (app.getUser() != null) {
            candId = app.getUser().getId();
            if (app.getUser().getEmail() != null && !app.getUser().getEmail().isBlank()) {
                candEmail = app.getUser().getEmail();
            }
            if (app.getUser().getName() != null && !app.getUser().getName().isBlank()) {
                candName = app.getUser().getName();
            } else if (app.getUser().getFirstName() != null) {
                candName = (app.getUser().getFirstName() + " " + (app.getUser().getLastName() != null ? app.getUser().getLastName() : "")).trim();
            }
        }

        long daysInStage = 0;
        if (app.getUpdatedAt() != null) {
            daysInStage = Duration.between(app.getUpdatedAt(), LocalDateTime.now()).toDays();
        } else if (app.getCreatedAt() != null) {
            daysInStage = Duration.between(app.getCreatedAt(), LocalDateTime.now()).toDays();
        }

        String assignedRecruiterName = null;
        if (app.getAssignedRecruiter() != null) {
            assignedRecruiterName = app.getAssignedRecruiter().getName();
            if (assignedRecruiterName == null || assignedRecruiterName.isBlank()) {
                assignedRecruiterName = app.getAssignedRecruiter().getEmail();
            }
        }

        String assignedHiringManagerName = null;
        if (app.getAssignedHiringManager() != null) {
            assignedHiringManagerName = app.getAssignedHiringManager().getName();
            if (assignedHiringManagerName == null || assignedHiringManagerName.isBlank()) {
                assignedHiringManagerName = app.getAssignedHiringManager().getEmail();
            }
        } else if (app.getAssignedHiringManagerId() != null) {
            assignedHiringManagerName = "Hiring Manager #" + app.getAssignedHiringManagerId();
        }

        Double avgRating = null;
        int evalCount = evaluations != null ? evaluations.size() : 0;
        if (evaluations != null && !evaluations.isEmpty()) {
            double sum = 0;
            int count = 0;
            for (CandidateEvaluation ev : evaluations) {
                if (ev.getRating() != null) {
                    sum += ev.getRating();
                    count++;
                }
            }
            if (count > 0) {
                avgRating = Math.round((sum / count) * 10.0) / 10.0;
            }
        }

        String interviewStatus = null;
        LocalDateTime nextInterviewAt = null;
        if (interviews != null && !interviews.isEmpty()) {
            Optional<Interview> nextScheduled = interviews.stream()
                    .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt() != null && i.getScheduledAt().isAfter(LocalDateTime.now()))
                    .min(Comparator.comparing(Interview::getScheduledAt));
            if (nextScheduled.isPresent()) {
                interviewStatus = "SCHEDULED";
                nextInterviewAt = nextScheduled.get().getScheduledAt();
            } else {
                interviewStatus = interviews.get(0).getStatus() != null ? interviews.get(0).getStatus().name() : null;
            }
        }

        ApplicationStatus status = app.getStatus() != null ? app.getStatus() : ApplicationStatus.APPLIED;
        int matchScore = 80 + (int) (app.getId() % 19);

        return PipelineCandidateCardDto.builder()
                .id(app.getId())
                .appId("HIR-" + app.getId())
                .candidateId(candId)
                .name(candName)
                .email(candEmail)
                .jobId(app.getJobId())
                .job(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                .location(app.getLocation() != null ? app.getLocation() : "Remote")
                .experience("3+ Yrs")
                .stage(formatStageName(status))
                .status(status)
                .appliedDate(app.getAppliedDate() != null ? app.getAppliedDate() : (app.getCreatedAt() != null ? app.getCreatedAt().toLocalDate() : LocalDate.now()))
                .appliedAt(app.getCreatedAt())
                .daysInStage(daysInStage)
                .assignedRecruiterId(app.getAssignedRecruiterId())
                .assignedRecruiterName(assignedRecruiterName)
                .assignedHiringManagerId(app.getAssignedHiringManagerId())
                .assignedHiringManagerName(assignedHiringManagerName)
                .candidateTags(app.getCandidateTags())
                .nextAction(app.getNextAction())
                .nextActionDueAt(app.getNextActionDueAt())
                .isNextActionOverdue(app.getNextActionDueAt() != null && app.getNextActionDueAt().isBefore(LocalDateTime.now()))
                .evaluationCount(evalCount)
                .averageRating(avgRating)
                .interviewStatus(interviewStatus)
                .nextInterviewAt(nextInterviewAt)
                .matchScore(matchScore)
                .version(app.getVersion())
                .build();
    }

    private void validateStageTransition(ApplicationStatus from, ApplicationStatus to, String reason) {
        if (from == ApplicationStatus.REJECTED) {
            throw new BadRequestException("Application has already reached terminal status REJECTED and cannot be moved");
        }
        if (from == ApplicationStatus.HIRED) {
            throw new BadRequestException("Application has already reached terminal status HIRED and cannot be moved");
        }
        if (from == ApplicationStatus.WITHDRAWN) {
            throw new BadRequestException("Application was withdrawn by the candidate and cannot be moved by recruiters");
        }
        if (to == ApplicationStatus.WITHDRAWN) {
            throw new BadRequestException("Recruiters cannot transition an application to WITHDRAWN. Only candidates may withdraw.");
        }
        if (to == ApplicationStatus.REJECTED && (reason == null || reason.isBlank())) {
            throw new BadRequestException("A valid rejection reason must be provided when rejecting an application");
        }
    }

    private boolean validateRecruiterCompanyMembership(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        return memberships.stream().anyMatch(m ->
                m.getCompany() != null
                && m.getCompany().getId().equals(companyId)
                && m.getStatus() == CompanyMemberStatus.ACTIVE
                && (m.getRole() == CompanyRole.RECRUITER
                    || m.getRole() == CompanyRole.HIRING_MANAGER
                    || m.getRole() == CompanyRole.COMPANY_ADMIN
                    || m.getRole() == CompanyRole.COMPANY_OWNER));
    }

    private User resolveUser(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UnauthorizedException("User not found: " + userEmail));
    }

    private Long resolveCompanyId(User user, Long explicitCompanyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            if (explicitCompanyId != null) return explicitCompanyId;
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            if (!memberships.isEmpty() && memberships.get(0).getCompany() != null) {
                return memberships.get(0).getCompany().getId();
            }
            return companyRepository.findFirstByOrderByIdAsc().map(Company::getId)
                    .orElseThrow(() -> new ResourceNotFoundException("No company found"));
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new UnauthorizedException("User has no active company membership");
        }

        if (explicitCompanyId != null) {
            boolean belongs = memberships.stream()
                    .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(explicitCompanyId));
            if (!belongs) {
                throw new UnauthorizedException("Access denied: User is not an active member of company " + explicitCompanyId);
            }
            return explicitCompanyId;
        }

        return memberships.get(0).getCompany().getId();
    }

    private List<RecruitmentStage> initializeDefaultStages() {
        List<RecruitmentStage> defaults = new ArrayList<>();
        defaults.add(RecruitmentStage.builder().stageCode("APPLIED").stageName("Applied").displayOrder(1).colorCode("#6366F1").build());
        defaults.add(RecruitmentStage.builder().stageCode("SCREENING").stageName("Screening").displayOrder(2).colorCode("#0EA5E9").build());
        defaults.add(RecruitmentStage.builder().stageCode("SHORTLISTED").stageName("Shortlisted").displayOrder(3).colorCode("#8B5CF6").build());
        defaults.add(RecruitmentStage.builder().stageCode("INTERVIEW").stageName("Interview").displayOrder(4).colorCode("#F59E0B").build());
        defaults.add(RecruitmentStage.builder().stageCode("OFFER").stageName("Offer").displayOrder(5).colorCode("#10B981").build());
        defaults.add(RecruitmentStage.builder().stageCode("HIRED").stageName("Hired").displayOrder(6).isTerminal(true).colorCode("#059669").build());
        return defaults;
    }

    private String formatStageName(ApplicationStatus status) {
        if (status == null) return "Applied";
        switch (status) {
            case APPLIED: return "Applied";
            case SCREENING: return "Screening";
            case SHORTLISTED: return "Shortlisted";
            case INTERVIEW: return "Interview";
            case OFFER: return "Offer";
            case HIRED: return "Hired";
            case REJECTED: return "Rejected";
            case WITHDRAWN: return "Withdrawn";
            default: return status.name();
        }
    }

    private void recordOutboxEvent(String eventType, String aggregateId, Long companyId, Map<String, Object> payload) {
        try {
            TransactionalOutboxService outboxService = transactionalOutboxServiceProvider != null ? transactionalOutboxServiceProvider.getIfAvailable() : null;
            if (outboxService != null) {
                EventEnvelope envelope = EventEnvelope.builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .aggregateType("RECRUITMENT_PIPELINE")
                        .aggregateId(aggregateId)
                        .tenantId(companyId)
                        .correlationId(UUID.randomUUID().toString())
                        .occurredAt(Instant.now())
                        .producer("hyrrapp-recruitment-pipeline")
                        .payload(payload)
                        .build();
                outboxService.recordEnvelope(envelope);
            }
        } catch (Exception e) {
            log.warn("Failed to record outbox event {}: {}", eventType, e.getMessage());
        }
    }

    private void evictPipelineCaches(Long companyId) {
        try {
            CacheManager cacheManager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
            if (cacheManager != null) {
                Cache appCache = cacheManager.getCache("hirr_applications");
                if (appCache != null) appCache.clear();
                Cache dashCache = cacheManager.getCache("hirr_dashboard");
                if (dashCache != null) dashCache.clear();
            }
        } catch (Exception e) {
            log.warn("Failed to evict pipeline caches: {}", e.getMessage());
        }
    }
}
