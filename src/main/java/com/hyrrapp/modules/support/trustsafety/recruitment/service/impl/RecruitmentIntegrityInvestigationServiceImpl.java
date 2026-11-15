package com.hyrrapp.modules.support.trustsafety.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.dto.AddRelatedEntityRequest;
import com.hyrrapp.modules.support.trustsafety.dto.RegisterInvestigationRequest;
import com.hyrrapp.modules.support.trustsafety.dto.TrustSafetyInvestigationResponse;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.*;
import com.hyrrapp.modules.support.trustsafety.recruitment.entity.RecruitmentInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.entity.RelatedInvestigationLinkEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.repository.*;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RecruitmentAllegationService;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RecruitmentIntegrityInvestigationService;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RiskIndicatorService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentIntegrityInvestigationServiceImpl implements RecruitmentIntegrityInvestigationService {

    private final RecruitmentInvestigationRepository recruitmentInvestigationRepository;
    private final RecruitmentAllegationRepository allegationRepository;
    private final TrustSafetyRiskIndicatorRepository riskIndicatorRepository;
    private final ProtectiveActionRecommendationRepository recommendationRepository;
    private final RelatedInvestigationLinkRepository relatedLinkRepository;
    private final TrustSafetyInvestigationRepository baseInvestigationRepository;
    private final TrustSafetyInvestigationService baseInvestigationService;
    private final RecruitmentAllegationService allegationService;
    private final RiskIndicatorService riskIndicatorService;
    private final TrustSafetyAuditService auditService;
    private final TrustSafetySecretSanitizer secretSanitizer;
    private final SupportSecurityEvaluator securityEvaluator;

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public RecruitmentInvestigationResponse createRecruitmentInvestigation(CreateRecruitmentInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateRecruitmentInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot create recruitment integrity investigation");
        }

        // 1. Snapshot Job & Company metadata if provided
        String jobTitle = null;
        String companyName = null;
        String jobLocation = null;
        String jobCompensation = null;
        String jobStatus = null;
        String companyDomain = null;
        String companyVerificationStatus = null;

        if (request.getTargetJobId() != null) {
            Optional<JobPosting> jobOpt = jobPostingRepository.findById(request.getTargetJobId());
            if (jobOpt.isPresent()) {
                JobPosting job = jobOpt.get();
                jobTitle = job.getTitle();
                companyName = job.getCompany();
                jobLocation = job.getLocation();
                jobCompensation = job.getSalaryMin() != null ? String.format("%s - %s", job.getSalaryMin(), job.getSalaryMax()) : null;
                jobStatus = job.getStatus();
                if (request.getTargetCompanyId() == null && job.getCompanyId() != null) {
                    request.setTargetCompanyId(job.getCompanyId());
                }
            }
        }

        if (request.getTargetCompanyId() != null) {
            Optional<Company> compOpt = companyRepository.findById(request.getTargetCompanyId());
            if (compOpt.isPresent()) {
                Company comp = compOpt.get();
                if (companyName == null) companyName = comp.getName();
                companyDomain = comp.getDomain();
                companyVerificationStatus = comp.getVerification();
            }
        }

        // 2. Delegate to Module 71 foundational case creation
        RegisterInvestigationRequest baseReq = RegisterInvestigationRequest.builder()
                .title(request.getTitle())
                .category("RECRUITMENT_INTEGRITY")
                .initialSummary(request.getInitialSummary())
                .severity(request.getSeverity() != null ? request.getSeverity() : "MEDIUM")
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .confidentialityLevel(request.getConfidentialityLevel() != null ? request.getConfidentialityLevel() : "CONFIDENTIAL")
                .reportingSource(request.getSourceReportType() != null ? request.getSourceReportType() : "INTERNAL_DETECTION")
                .assignedInvestigatorId(request.getAssignedInvestigatorId())
                .assignedInvestigatorName(request.getAssignedInvestigatorName())
                .assignedTeamId(request.getAssignedTeamId())
                .dueDate(request.getDueDate())
                .build();

        TrustSafetyInvestigationResponse baseResponse = baseInvestigationService.registerInvestigation(baseReq, principal);

        // 3. Persist specialized recruitment investigation entity
        RecruitmentInvestigationEntity recruitmentEntity = RecruitmentInvestigationEntity.builder()
                .investigationId(baseResponse.getId())
                .investigationReference(baseResponse.getInvestigationReference())
                .investigationSubType(request.getInvestigationSubType())
                .targetJobId(request.getTargetJobId())
                .targetCompanyId(request.getTargetCompanyId())
                .targetRecruiterUserId(request.getTargetRecruiterUserId())
                .sourceReportId(request.getSourceReportId())
                .sourceReportType(request.getSourceReportType() != null ? request.getSourceReportType() : "INTERNAL_DETECTION")
                .jobSnapshotTitle(jobTitle)
                .jobSnapshotCompanyName(companyName)
                .jobSnapshotLocation(jobLocation)
                .jobSnapshotCompensation(jobCompensation)
                .jobSnapshotStatus(jobStatus)
                .companySnapshotDomain(companyDomain)
                .companySnapshotVerificationStatus(companyVerificationStatus)
                .followUpRequired(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        RecruitmentInvestigationEntity savedRecruitment = recruitmentInvestigationRepository.save(recruitmentEntity);

        // 4. Link related platform entities in Module 71 table
        if (request.getTargetJobId() != null) {
            baseInvestigationService.addRelatedEntity(baseResponse.getId(), AddRelatedEntityRequest.builder()
                    .entityType("JOB")
                    .entityId(String.valueOf(request.getTargetJobId()))
                    .entityName(jobTitle)
                    .relationshipRole("SUBJECT")
                    .notes("Investigated Job Posting")
                    .build(), principal);
        }
        if (request.getTargetCompanyId() != null) {
            baseInvestigationService.addRelatedEntity(baseResponse.getId(), AddRelatedEntityRequest.builder()
                    .entityType("COMPANY")
                    .entityId(String.valueOf(request.getTargetCompanyId()))
                    .entityName(companyName)
                    .relationshipRole("REPORTED_ENTITY")
                    .notes("Employer Company")
                    .build(), principal);
        }
        if (request.getTargetRecruiterUserId() != null) {
            baseInvestigationService.addRelatedEntity(baseResponse.getId(), AddRelatedEntityRequest.builder()
                    .entityType("RECRUITER")
                    .entityId(String.valueOf(request.getTargetRecruiterUserId()))
                    .entityName("Recruiter User #" + request.getTargetRecruiterUserId())
                    .relationshipRole("RELATED_ENTITY")
                    .notes("Recruiting Agent Account")
                    .build(), principal);
        }

        // 5. Initial Allegation record if provided
        if (request.getInitialAllegation() != null) {
            request.getInitialAllegation().setTargetJobId(request.getTargetJobId());
            request.getInitialAllegation().setTargetCompanyId(request.getTargetCompanyId());
            request.getInitialAllegation().setSourceReportId(request.getSourceReportId());
            allegationService.recordAllegation(baseResponse.getId(), request.getInitialAllegation(), principal);
        }

        // 6. Check automated risk indicators
        if (request.getTargetJobId() != null) {
            List<RecruitmentInvestigationEntity> existingOnJob = recruitmentInvestigationRepository.findByTargetJobId(request.getTargetJobId());
            if (existingOnJob.size() > 1) {
                riskIndicatorService.generateRiskIndicator(baseResponse.getId(), GenerateRiskIndicatorRequest.builder()
                        .indicatorType("MULTIPLE_JOB_REPORTS")
                        .indicatorDescription("Multiple recruitment integrity investigations reference this job posting")
                        .plainLanguageExplanation(String.format("Job #%d is subject to %d distinct investigations on the platform.", request.getTargetJobId(), existingOnJob.size()))
                        .severity("HIGH")
                        .originatingRecordRef("JOB-" + request.getTargetJobId())
                        .build(), principal);
            }
        }

        if (companyVerificationStatus != null && "UNVERIFIED".equalsIgnoreCase(companyVerificationStatus)) {
            riskIndicatorService.generateRiskIndicator(baseResponse.getId(), GenerateRiskIndicatorRequest.builder()
                    .indicatorType("UNVERIFIED_RECRUITMENT_DOMAIN")
                    .indicatorDescription("Associated company has unverified verification status")
                    .plainLanguageExplanation(String.format("Company '%s' has unverified credentials requiring identity confirmation.", companyName != null ? companyName : "Target Company"))
                    .severity("MEDIUM")
                    .originatingRecordRef("COMP-" + request.getTargetCompanyId())
                    .build(), principal);
        }

        return mapToResponse(savedRecruitment, baseResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentInvestigationResponse getRecruitmentInvestigationById(Long id, UserPrincipal principal) {
        RecruitmentInvestigationEntity entity = recruitmentInvestigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment investigation not found with id: " + id));

        TrustSafetyInvestigationResponse baseResponse = baseInvestigationService.getInvestigationById(entity.getInvestigationId(), principal);
        return mapToResponse(entity, baseResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentInvestigationResponse getRecruitmentInvestigationByReference(String reference, UserPrincipal principal) {
        RecruitmentInvestigationEntity entity = recruitmentInvestigationRepository.findByInvestigationReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment investigation not found with reference: " + reference));

        TrustSafetyInvestigationResponse baseResponse = baseInvestigationService.getInvestigationByReference(reference, principal);
        return mapToResponse(entity, baseResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecruitmentInvestigationResponse> searchRecruitmentInvestigations(
            String subType,
            String finalFinding,
            Long companyId,
            Long jobId,
            Pageable pageable,
            UserPrincipal principal
    ) {
        if (!securityEvaluator.canViewRecruitmentDashboard()) {
            throw new AccessDeniedException("Access denied to search recruitment integrity investigations");
        }

        Page<RecruitmentInvestigationEntity> page = recruitmentInvestigationRepository.searchRecruitmentInvestigations(
                subType, finalFinding, companyId, jobId, pageable
        );

        List<RecruitmentInvestigationResponse> content = page.getContent().stream()
                .filter(r -> {
                    try {
                        baseInvestigationService.getInvestigationById(r.getInvestigationId(), principal);
                        return true;
                    } catch (AccessDeniedException ade) {
                        return false;
                    }
                })
                .map(r -> {
                    TrustSafetyInvestigationResponse base = baseInvestigationService.getInvestigationById(r.getInvestigationId(), principal);
                    return mapToResponse(r, base);
                })
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecruitmentInvestigationResponse> getQueueInvestigations(String queue, Pageable pageable, UserPrincipal principal) {
        if (!securityEvaluator.canViewRecruitmentDashboard()) {
            throw new AccessDeniedException("Access denied to view recruitment queues");
        }

        String normQueue = queue != null ? queue.toUpperCase() : "RECRUITMENT_ALL";
        Page<RecruitmentInvestigationEntity> page;

        switch (normQueue) {
            case "JOB_INVESTIGATIONS":
                page = recruitmentInvestigationRepository.findByInvestigationSubType("FRAUDULENT_JOB", pageable);
                break;
            case "COMPANY_INVESTIGATIONS":
                page = recruitmentInvestigationRepository.findByInvestigationSubType("SUSPICIOUS_COMPANY", pageable);
                break;
            case "SCAM_INVESTIGATIONS":
                page = recruitmentInvestigationRepository.findByInvestigationSubType("RECRUITMENT_SCAM", pageable);
                break;
            case "RECRUITMENT_ALL":
            default:
                page = recruitmentInvestigationRepository.findAll(pageable);
                break;
        }

        List<RecruitmentInvestigationResponse> content = page.getContent().stream()
                .filter(r -> {
                    try {
                        baseInvestigationService.getInvestigationById(r.getInvestigationId(), principal);
                        return true;
                    } catch (AccessDeniedException ade) {
                        return false;
                    }
                })
                .map(r -> {
                    TrustSafetyInvestigationResponse base = baseInvestigationService.getInvestigationById(r.getInvestigationId(), principal);
                    return mapToResponse(r, base);
                })
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public JobInvestigationContextDto getJobInvestigationContext(Long jobId, UserPrincipal principal) {
        if (!securityEvaluator.canViewRecruitmentDashboard()) {
            throw new AccessDeniedException("Access denied to view job investigation context");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        String recruiterName = "Unassigned";
        if (job.getAssignedRecruiterId() != null) {
            Optional<User> uOpt = userRepository.findById(job.getAssignedRecruiterId());
            if (uOpt.isPresent()) recruiterName = uOpt.get().getEmail();
        }

        List<RecruitmentAllegationResponse> allegations = allegationRepository.findByTargetJobId(jobId).stream()
                .map(a -> RecruitmentAllegationResponse.builder()
                        .id(a.getId())
                        .investigationId(a.getInvestigationId())
                        .investigationReference(a.getInvestigationReference())
                        .allegationCategory(a.getAllegationCategory())
                        .description(a.getDescription())
                        .targetJobId(a.getTargetJobId())
                        .isPaymentRequested(a.getIsPaymentRequested())
                        .reportedPaymentAmount(a.getReportedPaymentAmount())
                        .reportedPaymentCurrency(a.getReportedPaymentCurrency())
                        .allegationStatus(a.getAllegationStatus())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        List<RecruitmentInvestigationEntity> relatedInvestEntities = recruitmentInvestigationRepository.findByTargetJobId(jobId);
        List<RecruitmentInvestigationResponse> relatedResponses = relatedInvestEntities.stream()
                .map(r -> {
                    TrustSafetyInvestigationResponse base = baseInvestigationService.getInvestigationById(r.getInvestigationId(), principal);
                    return mapToResponse(r, base);
                })
                .collect(Collectors.toList());

        List<RiskIndicatorResponse> indicators = new ArrayList<>();
        for (RecruitmentInvestigationEntity rie : relatedInvestEntities) {
            indicators.addAll(riskIndicatorRepository.findByInvestigationId(rie.getInvestigationId()).stream()
                    .map(ind -> RiskIndicatorResponse.builder()
                            .id(ind.getId())
                            .investigationId(ind.getInvestigationId())
                            .investigationReference(ind.getInvestigationReference())
                            .indicatorType(ind.getIndicatorType())
                            .indicatorDescription(ind.getIndicatorDescription())
                            .plainLanguageExplanation(ind.getPlainLanguageExplanation())
                            .severity(ind.getSeverity())
                            .reviewStatus(ind.getReviewStatus())
                            .detectionTimestamp(ind.getDetectionTimestamp())
                            .build())
                    .toList());
        }

        return JobInvestigationContextDto.builder()
                .jobId(job.getId())
                .title(job.getTitle())
                .subtitle(job.getSubtitle())
                .company(job.getCompany())
                .companyId(job.getCompanyId())
                .companyDomain(job.getCompanyDomain())
                .location(job.getLocation())
                .workMode(job.getWorkMode())
                .status(job.getStatus())
                .description(job.getDescription())
                .compensationText(job.getSalaryMin() != null ? String.format("%s - %s", job.getSalaryMin(), job.getSalaryMax()) : null)
                .assignedRecruiterId(job.getAssignedRecruiterId())
                .recruiterName(recruiterName)
                .allegations(allegations)
                .riskIndicators(indicators)
                .relatedJobInvestigations(relatedResponses)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyInvestigationContextDto getCompanyInvestigationContext(Long companyId, UserPrincipal principal) {
        if (!securityEvaluator.canViewRecruitmentDashboard()) {
            throw new AccessDeniedException("Access denied to view company investigation context");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        List<JobPosting> jobs = jobPostingRepository.findByCompanyId(companyId);
        List<CompanyInvestigationContextDto.JobSummaryDto> jobSummaries = jobs.stream()
                .map(j -> CompanyInvestigationContextDto.JobSummaryDto.builder()
                        .id(j.getId())
                        .title(j.getTitle())
                        .status(j.getStatus())
                        .location(j.getLocation())
                        .build())
                .collect(Collectors.toList());

        List<RecruitmentAllegationResponse> allegations = allegationRepository.findByTargetCompanyId(companyId).stream()
                .map(a -> RecruitmentAllegationResponse.builder()
                        .id(a.getId())
                        .investigationId(a.getInvestigationId())
                        .investigationReference(a.getInvestigationReference())
                        .allegationCategory(a.getAllegationCategory())
                        .description(a.getDescription())
                        .targetCompanyId(a.getTargetCompanyId())
                        .isPaymentRequested(a.getIsPaymentRequested())
                        .reportedPaymentAmount(a.getReportedPaymentAmount())
                        .reportedPaymentCurrency(a.getReportedPaymentCurrency())
                        .allegationStatus(a.getAllegationStatus())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        List<RecruitmentInvestigationEntity> relatedInvestEntities = recruitmentInvestigationRepository.findByTargetCompanyId(companyId);
        List<RecruitmentInvestigationResponse> relatedResponses = relatedInvestEntities.stream()
                .map(r -> {
                    TrustSafetyInvestigationResponse base = baseInvestigationService.getInvestigationById(r.getInvestigationId(), principal);
                    return mapToResponse(r, base);
                })
                .collect(Collectors.toList());

        List<RiskIndicatorResponse> indicators = new ArrayList<>();
        for (RecruitmentInvestigationEntity rie : relatedInvestEntities) {
            indicators.addAll(riskIndicatorRepository.findByInvestigationId(rie.getInvestigationId()).stream()
                    .map(ind -> RiskIndicatorResponse.builder()
                            .id(ind.getId())
                            .investigationId(ind.getInvestigationId())
                            .investigationReference(ind.getInvestigationReference())
                            .indicatorType(ind.getIndicatorType())
                            .indicatorDescription(ind.getIndicatorDescription())
                            .plainLanguageExplanation(ind.getPlainLanguageExplanation())
                            .severity(ind.getSeverity())
                            .reviewStatus(ind.getReviewStatus())
                            .detectionTimestamp(ind.getDetectionTimestamp())
                            .build())
                    .toList());
        }

        return CompanyInvestigationContextDto.builder()
                .companyId(company.getId())
                .name(company.getName())
                .domain(company.getDomain())
                .website(company.getWebsite())
                .industry(company.getIndustry())
                .status(company.getStatus())
                .verificationStatus(company.getVerification())
                .description(company.getDescription())
                .contactPersonName(company.getContactPersonName())
                .contactEmail(company.getContactEmail())
                .activeJobPostings(jobSummaries)
                .companyAllegations(allegations)
                .companyRiskIndicators(indicators)
                .relatedCompanyInvestigations(relatedResponses)
                .build();
    }

    @Override
    @Transactional
    public RecruitmentInvestigationResponse recordInvestigationFinding(Long id, RecordInvestigationFindingRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canRecordRecruitmentFinding()) {
            throw new AccessDeniedException("Access denied: cannot record recruitment investigation finding");
        }

        RecruitmentInvestigationEntity entity = recruitmentInvestigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment investigation not found with id: " + id));

        entity.setFinalFinding(request.getFinalFinding());
        entity.setFindingRationale(secretSanitizer.sanitize(request.getFindingRationale()));
        entity.setFollowUpRequired(Boolean.TRUE.equals(request.getFollowUpRequired()));
        entity.setFollowUpNotes(secretSanitizer.sanitize(request.getFollowUpNotes()));
        entity.setUpdatedAt(LocalDateTime.now());

        RecruitmentInvestigationEntity saved = recruitmentInvestigationRepository.save(entity);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        auditService.recordAuditEvent(
                entity.getInvestigationId(),
                entity.getInvestigationReference(),
                "FINDING_RECORDED",
                null,
                entity.getFinalFinding(),
                actorId,
                principal != null ? principal.getUsername() : "Investigator",
                "Recorded recruitment investigation finding: " + entity.getFinalFinding(),
                String.format("{\"finalFinding\":\"%s\",\"followUpRequired\":%b}", entity.getFinalFinding(), entity.getFollowUpRequired())
        );

        TrustSafetyInvestigationResponse baseResponse = baseInvestigationService.getInvestigationById(entity.getInvestigationId(), principal);
        return mapToResponse(saved, baseResponse);
    }

    @Override
    @Transactional
    public RelatedInvestigationLinkResponse linkRelatedInvestigation(Long id, LinkRelatedInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateRecruitmentInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot link related investigations");
        }

        RecruitmentInvestigationEntity source = recruitmentInvestigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment investigation not found with id: " + id));

        if (source.getInvestigationId().equals(request.getTargetInvestigationId())) {
            throw new IllegalArgumentException("Cannot link investigation to itself");
        }

        TrustSafetyInvestigationEntity target = baseInvestigationRepository.findById(request.getTargetInvestigationId())
                .orElseThrow(() -> new ResourceNotFoundException("Target investigation not found with id: " + request.getTargetInvestigationId()));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";

        RelatedInvestigationLinkEntity link = RelatedInvestigationLinkEntity.builder()
                .sourceInvestigationId(source.getInvestigationId())
                .targetInvestigationId(target.getId())
                .relationshipType(request.getRelationshipType())
                .notes(request.getNotes())
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .build();

        RelatedInvestigationLinkEntity saved = relatedLinkRepository.save(link);

        auditService.recordAuditEvent(
                source.getInvestigationId(),
                source.getInvestigationReference(),
                "INVESTIGATION_LINKED",
                null,
                null,
                actorId,
                principal != null ? principal.getUsername() : "Investigator",
                String.format("Linked investigation %s with relationship %s", target.getInvestigationReference(), request.getRelationshipType()),
                String.format("{\"targetRef\":\"%s\",\"type\":\"%s\"}", target.getInvestigationReference(), request.getRelationshipType())
        );

        return RelatedInvestigationLinkResponse.builder()
                .id(saved.getId())
                .sourceInvestigationId(saved.getSourceInvestigationId())
                .sourceInvestigationReference(source.getInvestigationReference())
                .targetInvestigationId(saved.getTargetInvestigationId())
                .targetInvestigationReference(target.getInvestigationReference())
                .targetInvestigationTitle(target.getTitle())
                .relationshipType(saved.getRelationshipType())
                .notes(saved.getNotes())
                .createdById(saved.getCreatedById())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelatedInvestigationLinkResponse> getRelatedInvestigationLinks(Long id, UserPrincipal principal) {
        RecruitmentInvestigationEntity source = recruitmentInvestigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment investigation not found with id: " + id));

        baseInvestigationService.getInvestigationById(source.getInvestigationId(), principal);

        return relatedLinkRepository.findBySourceInvestigationId(source.getInvestigationId()).stream()
                .map(link -> {
                    String targetRef = "TSI-UNKNOWN";
                    String targetTitle = "Linked Case";
                    Optional<TrustSafetyInvestigationEntity> targetOpt = baseInvestigationRepository.findById(link.getTargetInvestigationId());
                    if (targetOpt.isPresent()) {
                        targetRef = targetOpt.get().getInvestigationReference();
                        targetTitle = targetOpt.get().getTitle();
                    }
                    return RelatedInvestigationLinkResponse.builder()
                            .id(link.getId())
                            .sourceInvestigationId(link.getSourceInvestigationId())
                            .sourceInvestigationReference(source.getInvestigationReference())
                            .targetInvestigationId(link.getTargetInvestigationId())
                            .targetInvestigationReference(targetRef)
                            .targetInvestigationTitle(targetTitle)
                            .relationshipType(link.getRelationshipType())
                            .notes(link.getNotes())
                            .createdById(link.getCreatedById())
                            .createdAt(link.getCreatedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void removeRelatedInvestigationLink(Long id, Long linkId, UserPrincipal principal) {
        if (!securityEvaluator.canCreateRecruitmentInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot remove related investigation link");
        }

        RecruitmentInvestigationEntity source = recruitmentInvestigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment investigation not found with id: " + id));

        RelatedInvestigationLinkEntity link = relatedLinkRepository.findById(linkId)
                .orElseThrow(() -> new ResourceNotFoundException("Link not found with id: " + linkId));

        relatedLinkRepository.delete(link);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        auditService.recordAuditEvent(
                source.getInvestigationId(),
                source.getInvestigationReference(),
                "INVESTIGATION_UNLINKED",
                null,
                null,
                actorId,
                principal != null ? principal.getUsername() : "Investigator",
                "Removed relationship link #" + linkId,
                String.format("{\"linkId\":%d}", linkId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentDashboardStatsDto getRecruitmentDashboardStats(UserPrincipal principal) {
        if (!securityEvaluator.canViewRecruitmentDashboard()) {
            throw new AccessDeniedException("Access denied to view recruitment dashboard stats");
        }

        long total = recruitmentInvestigationRepository.count();
        long fraudJobs = recruitmentInvestigationRepository.countByInvestigationSubType("FRAUDULENT_JOB");
        long suspCompanies = recruitmentInvestigationRepository.countByInvestigationSubType("SUSPICIOUS_COMPANY");
        long scams = recruitmentInvestigationRepository.countByInvestigationSubType("RECRUITMENT_SCAM");
        long offerFraud = recruitmentInvestigationRepository.countByInvestigationSubType("EMPLOYMENT_OFFER_FRAUD");
        long activeIndicators = riskIndicatorRepository.countByReviewStatus("ACTIVE");
        long pendingRecs = recommendationRepository.countByStatus("SUBMITTED_FOR_REVIEW");

        return RecruitmentDashboardStatsDto.builder()
                .totalRecruitmentInvestigations(total)
                .fraudulentJobCount(fraudJobs)
                .suspiciousCompanyCount(suspCompanies)
                .recruitmentScamCount(scams)
                .employmentOfferFraudCount(offerFraud)
                .unassignedCount(baseInvestigationRepository.findUnassigned(Pageable.unpaged()).getTotalElements())
                .awaitingReviewCount(baseInvestigationRepository.findAwaitingReview(Pageable.unpaged()).getTotalElements())
                .pendingRecommendationsCount(pendingRecs)
                .overdueCount(baseInvestigationRepository.findOverdue(LocalDateTime.now(), Pageable.unpaged()).getTotalElements())
                .activeRiskIndicatorsCount(activeIndicators)
                .resolvedCount(baseInvestigationRepository.countClosedInvestigations())
                .build();
    }

    private RecruitmentInvestigationResponse mapToResponse(RecruitmentInvestigationEntity entity, TrustSafetyInvestigationResponse baseResponse) {
        long allegationCount = allegationRepository.countByInvestigationId(entity.getInvestigationId());
        long activeIndicatorCount = riskIndicatorRepository.countByInvestigationIdAndReviewStatus(entity.getInvestigationId(), "ACTIVE");
        long pendingRecCount = recommendationRepository.countByInvestigationId(entity.getInvestigationId());
        long linksCount = relatedLinkRepository.findBySourceInvestigationId(entity.getInvestigationId()).size();

        return RecruitmentInvestigationResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .investigationSubType(entity.getInvestigationSubType())
                .targetJobId(entity.getTargetJobId())
                .targetCompanyId(entity.getTargetCompanyId())
                .targetRecruiterUserId(entity.getTargetRecruiterUserId())
                .sourceReportId(entity.getSourceReportId())
                .sourceReportType(entity.getSourceReportType())
                .jobSnapshotTitle(entity.getJobSnapshotTitle())
                .jobSnapshotCompanyName(entity.getJobSnapshotCompanyName())
                .jobSnapshotLocation(entity.getJobSnapshotLocation())
                .jobSnapshotCompensation(entity.getJobSnapshotCompensation())
                .jobSnapshotStatus(entity.getJobSnapshotStatus())
                .companySnapshotDomain(entity.getCompanySnapshotDomain())
                .companySnapshotVerificationStatus(entity.getCompanySnapshotVerificationStatus())
                .finalFinding(entity.getFinalFinding())
                .findingRationale(entity.getFindingRationale())
                .followUpRequired(entity.getFollowUpRequired())
                .followUpNotes(entity.getFollowUpNotes())
                .baseInvestigation(baseResponse)
                .allegationCount(allegationCount)
                .activeRiskIndicatorCount(activeIndicatorCount)
                .pendingRecommendationCount(pendingRecCount)
                .relatedLinksCount(linksCount)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
