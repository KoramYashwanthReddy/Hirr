package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.jobs.dto.EmployerTransparencyDto;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.jobs.service.JobDetailsService;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production-grade implementation of Module 22: Job Details, Employer Information & Job Transparency.
 * Authoritative business rules for job discovery, employer verification transparency,
 * application workflow continuity, compensation protection, and IDOR defense.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobDetailsServiceImpl implements JobDetailsService {

    private final JobPostingRepository jobPostingRepository;
    private final com.hyrrapp.modules.jobs.service.JobViewCounter viewCounter;
    private final CompanyRepository companyRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserSavedJobRepository userSavedJobRepository;
    private final JobStarRepository jobStarRepository;
    private final JobAuthorizationService jobAuthorizationService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final com.hyrrapp.modules.company.repository.CompanyVerificationRepository companyVerificationRepository;
    private final ObjectProvider<DynamicJobFormService> dynamicJobFormServiceProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final ObjectProvider<RedisKeyService> redisKeyServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.quality.JobQualityEvaluationService> jobQualityEvaluationServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.trust.TrustConsistencyValidationService> trustConsistencyValidationServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.compensation.JobCompensationService> jobCompensationServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.workplace.JobWorkplaceService> jobWorkplaceServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.requirements.JobRequirementsService> jobRequirementsServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.information.JobInformationHandlingService> jobInformationHandlingServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.requirements.classification.JobRequirementsClassificationService> jobRequirementsClassificationServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService> canonicalMatchingServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceService> jobVerificationEvidenceServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService> jobResponsivenessSignalServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public JobDetailDto getJobDetails(Long jobId, UserPrincipal principal) {
        if (jobId == null) {
            throw new ResourceNotFoundException("Job identifier must not be null");
        }

        CacheService cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        RedisKeyService redisKeyService = redisKeyServiceProvider != null ? redisKeyServiceProvider.getIfAvailable() : null;
        String publicCacheKey = (redisKeyService != null) ? redisKeyService.getPublicJobKey(jobId) : "hirr:jobs:detail:" + jobId;

        // 1. If anonymous public viewer, check Redis cache first
        if (principal == null && cacheService != null && cacheService.isAvailable()) {
            try {
                Optional<JobDetailDto> cached = cacheService.get(publicCacheKey, JobDetailDto.class);
                if (cached.isPresent()) {
                    JobDetailDto dto = cached.get();
                    // Passively increment views
                    try {
                        viewCounter.increment(jobId);
                    } catch (Exception ex) {
                        log.debug("Failed to increment viewsCount for cached job {}: {}", jobId, ex.getMessage());
                    }
                    return dto;
                }
            } catch (Exception ex) {
                log.debug("Public job cache get failed for key {}: {}", publicCacheKey, ex.getMessage());
            }
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        // 2. Enforce Server-Side Visibility & Tenant Boundaries
        boolean canView = jobAuthorizationService.canViewJob(job, principal);
        if (!canView) {
            log.warn("Unauthorized attempt to access job id {} by actor {}", jobId, principal != null ? principal.getUsername() : "anonymous");
            throw new ResourceNotFoundException("Job posting not found with id: " + jobId);
        }

        // 3. Resolve Viewer Authorization for Compensation & Internal Fields
        boolean canSeePrivateCompensation = isManagerOrAdmin(job, principal);

        // 4. Increment View Counter asynchronously / passively
        try {
            viewCounter.increment(jobId);
        } catch (Exception ex) {
            log.debug("Failed to increment viewsCount for job {}: {}", jobId, ex.getMessage());
        }

        // 5. Construct Full Enriched Job Details DTO
        JobDetailDto dto = mapToDetailDto(job, principal, canSeePrivateCompensation);

        // 6. If anonymous public viewer and job is active & approved, populate public cache with 300s TTL
        if (principal == null && cacheService != null && cacheService.isAvailable() && job.isPubliclyDiscoverable()) {
            try {
                cacheService.set(publicCacheKey, dto, 300L);
            } catch (Exception ex) {
                log.debug("Failed to write public job to cache for key {}: {}", publicCacheKey, ex.getMessage());
            }
        }

        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public JobDetailDto getJobDetails(Long jobId, Long userId) {
        UserPrincipal principal = null;
        if (userId != null) {
            Optional<User> userOpt = userRepository.findById(userId);
            if (userOpt.isPresent()) {
                principal = UserPrincipal.create(userOpt.get());
            }
        }
        return getJobDetails(jobId, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public JobPosting enrichJobPosting(JobPosting job, UserPrincipal principal) {
        if (job == null) return null;

        boolean canSeePrivateCompensation = isManagerOrAdmin(job, principal);
        if (Boolean.FALSE.equals(job.getIsSalaryDisclosed()) && !canSeePrivateCompensation) {
            job.setSalaryMin(null);
            job.setSalaryMax(null);
            job.setSalaryRange(Boolean.TRUE.equals(job.getIsSalaryNegotiable()) ? "Salary negotiable" : "Salary not disclosed");
        }

        // Employer transparency
        if (job.getCompanyId() != null) {
            companyRepository.findById(job.getCompanyId()).ifPresent(c -> {
                job.setCompanyLogoUrl(c.getLogoUrl());
                job.setCompanyIndustry(c.getIndustry());
                job.setCompanySize(c.getCompanySize());
                job.setCompanyWebsite(sanitizeExternalUrl(c.getWebsite()));
                job.setCompanyDescription(c.getDescription());
                boolean isVerified = "VERIFIED".equalsIgnoreCase(c.getVerification())
                        || "VERIFIED".equalsIgnoreCase(c.getVerificationStatus());
                if (!isVerified) {
                    isVerified = companyVerificationRepository.findByCompanyId(c.getId())
                            .map(cv -> cv.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.APPROVED)
                            .orElse(false);
                }
                job.setIsCompanyVerified(isVerified);
            });
        }

        // Application status
        if (principal != null) {
            Optional<JobApplication> app = jobApplicationRepository.findByJobIdAndUserId(job.getId(), principal.getId());
            if (app.isPresent()) {
                job.setHasApplied(true);
                job.setApplicationStatus(app.get().getStatus().name());
                job.setCanApply(false);
            } else {
                job.setHasApplied(false);
                job.setCanApply(job.isPubliclyDiscoverable() && !"CLOSED".equalsIgnoreCase(job.getStatus()));
            }

            boolean isSaved = (jobStarRepository != null && jobStarRepository.existsByUserIdAndJobId(principal.getId(), job.getId()))
                    || userSavedJobRepository.existsByUserIdAndJobId(principal.getId(), job.getId());
            job.setIsStarred(isSaved);
        } else {
            job.setHasApplied(false);
            job.setCanApply(job.isPubliclyDiscoverable() && !"CLOSED".equalsIgnoreCase(job.getStatus()));
            job.setIsStarred(false);
        }

        return job;
    }

    private JobDetailDto mapToDetailDto(JobPosting job, UserPrincipal principal, boolean canSeePrivateCompensation) {
        // A. Compensation Transparency (Module 16 & Module 31 Search-to-Detail Consistency)
        com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensationDto = null;
        if (jobCompensationServiceProvider != null && jobCompensationServiceProvider.getIfAvailable() != null) {
            try {
                compensationDto = jobCompensationServiceProvider.getIfAvailable().resolveCompensation(job, canSeePrivateCompensation);
            } catch (Exception ex) {
                log.debug("Failed to resolve compensation for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        boolean hasSalaryData = (compensationDto != null && compensationDto.getDisclosureStatus() == com.hyrrapp.modules.jobs.compensation.SalaryDisclosureStatus.DISCLOSED)
                || job.getSalaryMin() != null
                || job.getSalaryMax() != null
                || (job.getSalaryRange() != null && !job.getSalaryRange().isBlank() && !job.getSalaryRange().equalsIgnoreCase("Not Disclosed"));
        boolean isDisclosed = (!Boolean.FALSE.equals(job.getIsSalaryDisclosed()) && hasSalaryData) || canSeePrivateCompensation;

        String salaryDisplay;
        BigDecimal salaryMin = null;
        BigDecimal salaryMax = null;

        if (compensationDto != null && compensationDto.getDisplayLabel() != null && (!Boolean.FALSE.equals(job.getIsSalaryDisclosed()) || canSeePrivateCompensation)) {
            salaryDisplay = compensationDto.getDisplayLabel();
            if (isDisclosed) {
                salaryMin = job.getSalaryMin();
                salaryMax = job.getSalaryMax();
            }
        } else if (!isDisclosed) {
            salaryDisplay = Boolean.TRUE.equals(job.getIsSalaryNegotiable()) ? "Salary negotiable" : "Salary not disclosed";
        } else if (job.getFormattedSalary(canSeePrivateCompensation) != null) {
            salaryDisplay = job.getFormattedSalary(canSeePrivateCompensation);
            if (Boolean.TRUE.equals(job.getIsSalaryNegotiable()) && !salaryDisplay.contains("Negotiable")) {
                salaryDisplay += " (Negotiable)";
            }
            salaryMin = job.getSalaryMin();
            salaryMax = job.getSalaryMax();
        } else {
            salaryDisplay = Boolean.TRUE.equals(job.getIsSalaryNegotiable()) ? "Salary negotiable" : "Salary not disclosed";
        }
        String salaryRange = salaryDisplay;

        // B. Employer Transparency Section
        EmployerTransparencyDto employer = buildEmployerTransparency(job);

        // C. Application State Continuity & Lifecycle (Module 31)
        boolean hasApplied = false;
        String applicationStatus = null;
        Long applicationId = null;
        LocalDateTime appliedAt = null;
        boolean canApply;

        boolean isExpired = "EXPIRED".equalsIgnoreCase(job.getStatus())
                || (job.getExpiresAt() != null && job.getExpiresAt().isBefore(LocalDateTime.now()));
        boolean isClosed = "CLOSED".equalsIgnoreCase(job.getStatus()) || job.getClosedAt() != null || isExpired;
        boolean isOpen = "ACTIVE".equalsIgnoreCase(job.getStatus()) && !isExpired && !isClosed;
        boolean isPaused = "PAUSED".equalsIgnoreCase(job.getStatus()) || job.getPausedAt() != null;

        if (principal != null) {
            Optional<JobApplication> appOpt = jobApplicationRepository.findByJobIdAndUserId(job.getId(), principal.getId());
            if (appOpt.isPresent()) {
                JobApplication app = appOpt.get();
                hasApplied = true;
                applicationStatus = app.getStatus() != null ? app.getStatus().name() : "APPLIED";
                applicationId = app.getId();
                appliedAt = app.getCreatedAt();
                canApply = false;
            } else {
                canApply = isOpen;
            }
        } else {
            canApply = isOpen;
        }

        // D. Starred / Saved State Continuity
        boolean isStarred = false;
        if (principal != null) {
            isStarred = (jobStarRepository != null && jobStarRepository.existsByUserIdAndJobId(principal.getId(), job.getId()))
                    || userSavedJobRepository.existsByUserIdAndJobId(principal.getId(), job.getId());
        }

        // E. Structured Lists
        List<String> responsibilitiesList = parseStructuredText(job.getResponsibilities());
        List<String> skillsList = parseTokens(job.getSkills());
        List<String> reqSkillsList = parseTokens(job.getRequiredSkills());
        List<String> prefSkillsList = parseTokens(job.getPreferredSkills());
        List<String> reqQualsList = parseStructuredText(job.getRequiredQualifications());
        List<String> prefQualsList = parseStructuredText(job.getPreferredQualifications());

        // Module 32 — Employer, Recruiter, Job Authenticity & Verification Evidence Presentation
        com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto verificationEvidenceDto = null;
        if (jobVerificationEvidenceServiceProvider != null && jobVerificationEvidenceServiceProvider.getIfAvailable() != null) {
            try {
                verificationEvidenceDto = jobVerificationEvidenceServiceProvider.getIfAvailable().resolveVerificationEvidence(job);
            } catch (Exception ex) {
                log.debug("Failed to resolve verification evidence for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // F. Badges & Trust Verification
        boolean isEmpVerified = verificationEvidenceDto != null && verificationEvidenceDto.getEmployerVerification() != null
                ? Boolean.TRUE.equals(verificationEvidenceDto.getEmployerVerification().getIsVerified())
                : (Boolean.TRUE.equals(employer.getIsVerified()) || Boolean.TRUE.equals(job.getIsCompanyVerified()));
        String employerVerifStatus = verificationEvidenceDto != null && verificationEvidenceDto.getEmployerVerification() != null
                ? verificationEvidenceDto.getEmployerVerification().getStatus()
                : (isEmpVerified ? "VERIFIED" : "UNVERIFIED");

        String jobAuthStatus = verificationEvidenceDto != null && verificationEvidenceDto.getJobAuthenticity() != null
                ? verificationEvidenceDto.getJobAuthenticity().getAuthenticityStatus()
                : "NOT_REVIEWED";
        if (verificationEvidenceDto == null) {
            if ("APPROVED".equalsIgnoreCase(job.getApprovalStatus())) {
                jobAuthStatus = "VERIFIED";
            } else if ("PENDING_APPROVAL".equalsIgnoreCase(job.getApprovalStatus())) {
                jobAuthStatus = "PENDING_REVIEW";
            } else if ("REJECTED".equalsIgnoreCase(job.getApprovalStatus())) {
                jobAuthStatus = "REJECTED";
            } else if ("PAUSED".equalsIgnoreCase(job.getStatus())) {
                jobAuthStatus = "RESTRICTED";
            }
        }

        String trustLabel = verificationEvidenceDto != null && verificationEvidenceDto.getTrustBadgeLabel() != null
                ? verificationEvidenceDto.getTrustBadgeLabel()
                : (isEmpVerified ? "Verified Employer" : "Standard Listing");

        List<JobSearchResultDto.JobBadgeDto> badges = new ArrayList<>();
        if (job.hasActivePromotion()) {
            String badgeText = "URGENT_HIRING".equalsIgnoreCase(job.getPromotionTier()) ? "Urgent Hiring" : "Featured";
            badges.add(new JobSearchResultDto.JobBadgeDto("featured", badgeText));
        }
        badges.add(new JobSearchResultDto.JobBadgeDto("easy-apply", "Easy Apply"));
        if (job.getApplicationsCount() != null && job.getApplicationsCount() < 10) {
            badges.add(new JobSearchResultDto.JobBadgeDto("early-applicant", "Early Applicant"));
        }
        if (isEmpVerified) {
            badges.add(new JobSearchResultDto.JobBadgeDto("verified", "Verified Employer"));
        }
        if ("VERIFIED".equalsIgnoreCase(jobAuthStatus)) {
            badges.add(new JobSearchResultDto.JobBadgeDto("authenticity-confirmed", "Authenticity Confirmed"));
        }

        String postedTime = formatRelativeTime(job.getPublishedAt() != null ? job.getPublishedAt() : job.getCreatedAt());

        // G. Screening Questions
        List<JobFormFieldDto> screeningQuestions = null;
        if (Boolean.TRUE.equals(job.getHasScreeningQuestions())) {
            try {
                DynamicJobFormService formService = dynamicJobFormServiceProvider != null ? dynamicJobFormServiceProvider.getIfAvailable() : null;
                if (formService != null) {
                    JobFormVersionDto formVersion = formService.getPublishedVersionForJob(job.getId());
                    if (formVersion != null && formVersion.getFields() != null) {
                        screeningQuestions = formVersion.getFields();
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not resolve screening questions for job {}: {}", job.getId(), ex.getMessage());
            }
        }

        // H. Related Jobs / Rule-Based Recommendations
        List<JobSearchResultDto> relatedJobs = resolveRelatedJobs(job, principal);

        String companyClass = "comp-color-" + Math.abs((employer.getName() != null ? employer.getName().hashCode() : 0) % 6);
        String logoText = employer.getLogoText();

        // Module 14 — Job Freshness, Data Completeness & Stale Information Detection
        com.hyrrapp.modules.jobs.quality.JobInformationQualityDto qualityDto = null;
        if (jobQualityEvaluationServiceProvider != null && jobQualityEvaluationServiceProvider.getIfAvailable() != null) {
            try {
                qualityDto = jobQualityEvaluationServiceProvider.getIfAvailable().evaluateQuality(job);
            } catch (Exception ex) {
                log.debug("Failed to evaluate job quality for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // Module 15 — Trust Signal Consistency, Provenance & End-to-End Verification
        com.hyrrapp.modules.jobs.trust.JobTrustAssessmentDto trustAssessmentDto = null;
        if (trustConsistencyValidationServiceProvider != null && trustConsistencyValidationServiceProvider.getIfAvailable() != null) {
            try {
                trustAssessmentDto = trustConsistencyValidationServiceProvider.getIfAvailable().evaluateTrustConsistency(job);
            } catch (Exception ex) {
                log.debug("Failed to evaluate trust consistency for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // Module 16 compensationDto was resolved in Step A above

        // Module 17 — Employment Type, Work Mode, Workplace Location & Working Conditions Integration
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceDto = null;
        if (jobWorkplaceServiceProvider != null && jobWorkplaceServiceProvider.getIfAvailable() != null) {
            try {
                workplaceDto = jobWorkplaceServiceProvider.getIfAvailable().resolveWorkplaceArrangement(job);
            } catch (Exception ex) {
                log.debug("Failed to resolve workplace arrangement for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // Module 18 — Benefits, Experience Requirements, Qualifications & Job Requirement Completeness
        com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsDto = null;
        if (jobRequirementsServiceProvider != null && jobRequirementsServiceProvider.getIfAvailable() != null) {
            try {
                requirementsDto = jobRequirementsServiceProvider.getIfAvailable().resolveRequirements(job);
            } catch (Exception ex) {
                log.debug("Failed to resolve requirements for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // Module 19 — Missing, Unavailable, Unverified & Conflicting Job Information Handling
        com.hyrrapp.modules.jobs.information.JobInformationHandlingDto infoDto = null;
        if (jobInformationHandlingServiceProvider != null && jobInformationHandlingServiceProvider.getIfAvailable() != null) {
            try {
                infoDto = jobInformationHandlingServiceProvider.getIfAvailable().evaluateInformationHandling(job, canSeePrivateCompensation);
            } catch (Exception ex) {
                log.debug("Failed to resolve information handling for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        com.hyrrapp.modules.jobs.requirements.classification.JobRequirementsClassificationDto classificationDto =
                (jobRequirementsClassificationServiceProvider != null && jobRequirementsClassificationServiceProvider.getIfAvailable() != null)
                        ? jobRequirementsClassificationServiceProvider.getIfAvailable().resolveClassification(job)
                        : null;

        com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto matchResultDto = null;
        if (principal != null && principal.getId() != null && canonicalMatchingServiceProvider != null && canonicalMatchingServiceProvider.getIfAvailable() != null) {
            try {
                matchResultDto = canonicalMatchingServiceProvider.getIfAvailable().evaluateJobMatch(principal, job.getId());
            } catch (Exception ex) {
                log.debug("Failed to evaluate candidate job matching for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // Module 37 — Recruiter Response Commitments & Pre-Application Responsiveness Signals
        com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto responsivenessSignalDto = null;
        if (jobResponsivenessSignalServiceProvider != null && jobResponsivenessSignalServiceProvider.getIfAvailable() != null) {
            try {
                responsivenessSignalDto = jobResponsivenessSignalServiceProvider.getIfAvailable().resolveJobSignal(job.getId());
            } catch (Exception ex) {
                log.debug("Failed to resolve responsiveness signal for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        return JobDetailDto.builder()
                .id(job.getId())
                .companyId(job.getCompanyId())
                .userId(job.getUserId())
                .title(job.getTitle() != null ? job.getTitle() : "Untitled Role")
                .subtitle(job.getSubtitle())
                .company(employer.getName())
                .companyName(employer.getName())
                .companyDomain(employer.getDomain())
                .companyLogoUrl(employer.getLogoUrl())
                .logoText(logoText)
                .companyClass(companyClass)
                .companyIndustry(employer.getIndustry())
                .companySize(employer.getCompanySize())
                .companyWebsite(employer.getWebsite())
                .companyDescription(employer.getDescription())
                .companyLocation(employer.getHeadquarters())
                .isCompanyVerified(employer.getIsVerified())
                .companyProfileUrl(employer.getPublicProfileUrl())
                .employer(employer)
                .location(job.getLocation() != null ? job.getLocation() : "Remote / On-site")
                .locationId(job.getLocationId())
                .workMode(job.getWorkMode() != null ? job.getWorkMode() : "On-site")
                .workplaceType(job.getWorkplaceType())
                .employmentType(job.getEmploymentType() != null ? job.getEmploymentType() : "Full-time")
                .department(job.getDepartment() != null ? job.getDepartment() : "General")
                .categoryId(job.getCategoryId())
                .experienceLevel(job.getExperienceLevel())
                .minExperienceYears(job.getMinExperienceYears())
                .maxExperienceYears(job.getMaxExperienceYears())
                .experienceRangeFormatted(job.getFormattedExperienceRange())
                .educationRequirement(job.getEducationRequirement())
                .certificationsRequirement(job.getCertificationsRequirement())
                .salary(salaryDisplay)
                .salaryRange(salaryRange)
                .salaryDisplay(salaryDisplay)
                .salaryMin(salaryMin)
                .salaryMax(salaryMax)
                .currency(job.getCurrency() != null ? job.getCurrency() : "INR")
                .payPeriod(job.getPayPeriod() != null ? job.getPayPeriod() : "ANNUAL")
                .compensationType(job.getCompensationType() != null ? job.getCompensationType() : "RANGE")
                .isSalaryNegotiable(Boolean.TRUE.equals(job.getIsSalaryNegotiable()))
                .isSalaryDisclosed(isDisclosed)
                .description(job.getDescription())
                .responsibilities(responsibilitiesList)
                .skills(job.getSkills())
                .skillsList(skillsList)
                .requiredSkills(job.getRequiredSkills())
                .requiredSkillsList(reqSkillsList)
                .preferredSkills(job.getPreferredSkills())
                .preferredSkillsList(prefSkillsList)
                .requiredQualifications(job.getRequiredQualifications())
                .requiredQualificationsList(reqQualsList)
                .preferredQualifications(job.getPreferredQualifications())
                .preferredQualificationsList(prefQualsList)
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 1)
                .benefits(job.getBenefits())
                .customFields(job.getCustomFields())
                .applicationsCount(job.getApplicationsCount() != null ? job.getApplicationsCount() : 0)
                .viewsCount(job.getViewsCount() != null ? job.getViewsCount() : 0)
                .savedCount(job.getSavedCount() != null ? job.getSavedCount() : 0)
                .starCount(job.getSavedCount() != null ? job.getSavedCount() : 0)
                .totalStars(job.getSavedCount() != null ? job.getSavedCount().longValue() : 0L)
                .requireResume(job.getRequireResume() != null ? job.getRequireResume() : true)
                .autoReply(job.getAutoReply() != null ? job.getAutoReply() : true)
                .status(job.getStatus() != null ? job.getStatus() : "ACTIVE")
                .approvalStatus(job.getApprovalStatus() != null ? job.getApprovalStatus() : "APPROVED")
                .isOpen(isOpen)
                .isExpired(isExpired)
                .isClosed(isClosed)
                .isPaused(isPaused)
                .hasApplied(hasApplied)
                .applicationStatus(applicationStatus)
                .applicationId(applicationId)
                .appliedAt(appliedAt)
                .canApply(canApply)
                .isStarred(isStarred)
                .isSaved(isStarred)
                .easyApply(true)
                .externalApplyUrl(sanitizeExternalUrl(job.getExternalApplyUrl()))
                .hasScreeningQuestions(Boolean.TRUE.equals(job.getHasScreeningQuestions()))
                .screeningQuestions(screeningQuestions)
                .isFeatured(Boolean.TRUE.equals(job.getIsFeatured()))
                .promotionTier(job.getPromotionTier())
                .promotionExpiresAt(job.getPromotionExpiresAt())
                .publishedAt(job.getPublishedAt())
                .expiresAt(job.getExpiresAt())
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .postedTime(postedTime)
                .badges(badges)
                .relatedJobs(relatedJobs)
                .isCompanyVerified(isEmpVerified)
                .employerVerified(isEmpVerified)
                .employerVerificationStatus(employerVerifStatus)
                .jobAuthenticityStatus(jobAuthStatus)
                .trustBadgeLabel(trustLabel)
                .recruiter(verificationEvidenceDto != null ? verificationEvidenceDto.getRecruiterSummary() : null)
                .verificationEvidence(verificationEvidenceDto)
                .informationQuality(qualityDto)
                .trustAssessment(trustAssessmentDto)
                .compensation(compensationDto)
                .workplaceArrangement(workplaceDto)
                .requirementsSummary(requirementsDto)
                .informationHandling(infoDto)
                .requirementsClassification(classificationDto)
                .matchResult(matchResultDto)
                .responsivenessSignal(responsivenessSignalDto)
                .build();
    }

    private EmployerTransparencyDto buildEmployerTransparency(JobPosting job) {
        if (job.getCompanyId() != null) {
            Optional<Company> compOpt = companyRepository.findById(job.getCompanyId());
            if (compOpt.isPresent()) {
                Company c = compOpt.get();
                boolean isVerified = "VERIFIED".equalsIgnoreCase(c.getVerification())
                        || "VERIFIED".equalsIgnoreCase(c.getVerificationStatus());
                if (!isVerified) {
                    isVerified = companyVerificationRepository.findByCompanyId(c.getId())
                            .map(cv -> cv.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.APPROVED)
                            .orElse(false);
                }

                String name = c.getName() != null && !c.getName().isBlank() ? c.getName() : job.getCompany();
                String logoText = (name != null && !name.isBlank())
                        ? (name.length() >= 3 ? name.substring(0, 3).toUpperCase() : name.toUpperCase())
                        : "HIR";

                String hq = StreamBuilder(c.getCity(), c.getState(), c.getCountry());
                int activeJobs = (int) jobPostingRepository.countByCompanyIdAndStatus(c.getId(), "ACTIVE");

                return EmployerTransparencyDto.builder()
                        .id(c.getId())
                        .name(name)
                        .domain(c.getDomain())
                        .website(sanitizeExternalUrl(c.getWebsite()))
                        .logoUrl(c.getLogoUrl())
                        .logoText(logoText)
                        .industry(c.getIndustry())
                        .companySize(c.getCompanySize())
                        .headquarters(hq)
                        .description(c.getDescription())
                        .isVerified(isVerified)
                        .verificationStatus(c.getVerificationStatus() != null ? c.getVerificationStatus() : c.getVerification())
                        .verificationBadgeText(isVerified ? "Verified Employer" : "Unverified")
                        .publicProfileUrl("/app/user/view-company/view-company.html?companyId=" + c.getId())
                        .foundedYear(c.getFoundedYear())
                        .activeJobsCount(activeJobs)
                        .build();
            }
        }

        // Direct/Individual poster fallback
        String fallbackName = job.getCompany() != null && !job.getCompany().isBlank() ? job.getCompany() : "Direct Employer";
        String logoText = fallbackName.length() >= 3 ? fallbackName.substring(0, 3).toUpperCase() : fallbackName.toUpperCase();

        return EmployerTransparencyDto.builder()
                .id(job.getCompanyId())
                .name(fallbackName)
                .domain(job.getCompanyDomain())
                .logoText(logoText)
                .headquarters(job.getLocation())
                .isVerified(false)
                .verificationStatus("UNVERIFIED")
                .verificationBadgeText("Unverified")
                .build();
    }

    private List<JobSearchResultDto> resolveRelatedJobs(JobPosting job, UserPrincipal principal) {
        List<JobPosting> related = Collections.emptyList();
        if (job.getCategoryId() != null) {
            related = jobPostingRepository.findTop4ByCategoryIdAndStatusIgnoreCaseAndIdNot(job.getCategoryId(), "ACTIVE", job.getId());
        }
        if (related.isEmpty() && job.getDepartment() != null && !job.getDepartment().isBlank()) {
            related = jobPostingRepository.findTop4ByDepartmentIgnoreCaseAndStatusIgnoreCaseAndIdNot(job.getDepartment(), "ACTIVE", job.getId());
        }

        Long currentUserId = principal != null ? principal.getId() : null;
        return related.stream()
                .filter(JobPosting::isPubliclyDiscoverable)
                .map(r -> {
                    boolean isSaved = currentUserId != null && userSavedJobRepository.existsByUserIdAndJobId(currentUserId, r.getId());
                    boolean hasApplied = currentUserId != null && jobApplicationRepository.existsByJobIdAndUserId(r.getId(), currentUserId);
                    String companyClass = "comp-color-" + Math.abs((r.getCompany() != null ? r.getCompany().hashCode() : 0) % 6);
                    String logoText = (r.getCompany() != null && !r.getCompany().isBlank())
                            ? (r.getCompany().length() >= 3 ? r.getCompany().substring(0, 3).toUpperCase() : r.getCompany().toUpperCase())
                            : "HIR";

                    boolean isDisclosed = !Boolean.FALSE.equals(r.getIsSalaryDisclosed());
                    String salaryDisplay = isDisclosed ? (r.getFormattedSalary(false) != null ? r.getFormattedSalary(false) : "Competitive Compensation") : "Competitive";

                    return JobSearchResultDto.builder()
                            .id(r.getId())
                            .companyId(r.getCompanyId())
                            .title(r.getTitle())
                            .company(r.getCompany())
                            .location(r.getLocation())
                            .workplaceType(r.getWorkplaceType())
                            .employmentType(r.getEmploymentType())
                            .department(r.getDepartment())
                            .salary(salaryDisplay)
                            .postedTime(formatRelativeTime(r.getPublishedAt() != null ? r.getPublishedAt() : r.getCreatedAt()))
                            .logoText(logoText)
                            .companyClass(companyClass)
                            .isSaved(isSaved)
                            .hasApplied(hasApplied)
                            .isFeatured(Boolean.TRUE.equals(r.getIsFeatured()))
                            .build();
                })
                .collect(Collectors.toList());
    }

    private boolean isManagerOrAdmin(JobPosting job, UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        if (principal.getAuthorities() != null) {
            for (org.springframework.security.core.GrantedAuthority ga : principal.getAuthorities()) {
                if ("ROLE_ADMIN".equalsIgnoreCase(ga.getAuthority()) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(ga.getAuthority())) {
                    return true;
                }
            }
        }
        if (job.getCompanyId() != null && principal.getId() != null) {
            Optional<CompanyMember> member = companyMemberRepository.findByCompanyIdAndUserId(job.getCompanyId(), principal.getId());
            return member.isPresent() && member.get().getStatus() == CompanyMemberStatus.ACTIVE;
        }
        if (job.getUserId() != null && principal.getId() != null) {
            return job.getUserId().equals(principal.getId());
        }
        return false;
    }

    private String sanitizeExternalUrl(String url) {
        if (url == null || url.isBlank()) return null;
        String trimmed = url.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        return null;
    }

    private List<String> parseStructuredText(String text) {
        if (text == null || text.isBlank()) return Collections.emptyList();
        return Arrays.stream(text.split("\n"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }

    private List<String> parseTokens(String text) {
        if (text == null || text.isBlank()) return Collections.emptyList();
        return Arrays.stream(text.split("[,;\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }

    private String formatRelativeTime(LocalDateTime date) {
        if (date == null) return "Recently posted";
        long hours = ChronoUnit.HOURS.between(date, LocalDateTime.now());
        if (hours < 1) return "Just now";
        if (hours < 24) return hours + (hours == 1 ? " hour ago" : " hours ago");
        long days = ChronoUnit.DAYS.between(date, LocalDateTime.now());
        return days + (days == 1 ? " day ago" : " days ago");
    }

    private String StreamBuilder(String... parts) {
        return Arrays.stream(parts)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining(", "));
    }
}
