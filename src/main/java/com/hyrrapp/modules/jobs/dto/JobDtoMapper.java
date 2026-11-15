package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.superadmin.dto.CreateJobRequest;
import com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * High-performance, null-safe mapper between canonical JobPosting entities,
 * standardized domain DTOs, and existing legacy role-specific DTOs.
 */
public final class JobDtoMapper {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private JobDtoMapper() {
        // Utility class
    }

    public static String formatReqCode(Long id) {
        if (id == null) return "REQ-DRAFT";
        return String.format("REQ-2026-%03d", id);
    }

    public static JobResponse toResponse(JobPosting entity) {
        return toResponse(entity, true);
    }

    public static JobResponse toResponse(JobPosting entity, boolean isViewerAuthorized) {
        if (entity == null) return null;

        String skills = entity.getSkills();
        String formattedDate = entity.getCreatedAt() != null ? entity.getCreatedAt().format(DATE_FORMATTER) : null;
        String workMode = entity.getWorkMode() != null ? entity.getWorkMode()
                : (entity.getEmploymentType() != null && entity.getEmploymentType().toLowerCase().contains("remote") ? "Remote" : "On-site");

        boolean disclosed = !Boolean.FALSE.equals(entity.getIsSalaryDisclosed());
        boolean showSalaryDetails = isViewerAuthorized || disclosed;

        java.math.BigDecimal salaryMin = showSalaryDetails ? entity.getSalaryMin() : null;
        java.math.BigDecimal salaryMax = showSalaryDetails ? entity.getSalaryMax() : null;
        String salaryRange = entity.getFormattedSalary(isViewerAuthorized);

        boolean isEmpVerified = Boolean.TRUE.equals(entity.getIsCompanyVerified());
        String employerVerifStatus = isEmpVerified ? "VERIFIED" : "UNVERIFIED";

        String jobAuthStatus = "NOT_REVIEWED";
        if ("APPROVED".equalsIgnoreCase(entity.getApprovalStatus())) {
            jobAuthStatus = "VERIFIED";
        } else if ("PENDING_APPROVAL".equalsIgnoreCase(entity.getApprovalStatus())) {
            jobAuthStatus = "PENDING_REVIEW";
        } else if ("REJECTED".equalsIgnoreCase(entity.getApprovalStatus())) {
            jobAuthStatus = "REJECTED";
        } else if ("PAUSED".equalsIgnoreCase(entity.getStatus())) {
            jobAuthStatus = "RESTRICTED";
        }

        String trustLabel;
        if (isEmpVerified && "VERIFIED".equalsIgnoreCase(jobAuthStatus)) {
            trustLabel = "Verified Employer & Authenticity Confirmed";
        } else if (isEmpVerified) {
            trustLabel = "Verified Employer";
        } else if ("VERIFIED".equalsIgnoreCase(jobAuthStatus)) {
            trustLabel = "Authenticity Confirmed";
        } else if ("PENDING_REVIEW".equalsIgnoreCase(jobAuthStatus)) {
            trustLabel = "Under Authenticity Review";
        } else {
            trustLabel = "Standard Listing";
        }

        // Module 14 — Job Freshness, Data Completeness & Stale Information Detection
        com.hyrrapp.modules.jobs.quality.JobQualityEvaluationServiceImpl defaultQualityEvaluator =
                new com.hyrrapp.modules.jobs.quality.JobQualityEvaluationServiceImpl();
        com.hyrrapp.modules.jobs.quality.JobInformationQualityDto qualityDto =
                defaultQualityEvaluator.evaluateQuality(entity);

        // Module 15 — Trust Signal Consistency, Provenance & End-to-End Verification
        com.hyrrapp.modules.jobs.trust.JobTrustAssessmentDto trustAssessmentDto =
                com.hyrrapp.modules.jobs.trust.JobTrustAssessmentDto.builder()
                        .jobId(entity.getId())
                        .companyStatus(isEmpVerified ? "VERIFIED" : "UNVERIFIED")
                        .publisherStatus("AUTHORIZED")
                        .jobLifecycleStatus(entity.getStatus() != null ? entity.getStatus().toUpperCase() : "ACTIVE")
                        .freshnessStatus(qualityDto != null && qualityDto.getFreshnessStatus() != null ? qualityDto.getFreshnessStatus().name() : "UNKNOWN")
                        .completenessStatus(qualityDto != null && qualityDto.getCompletenessStatus() != null ? qualityDto.getCompletenessStatus().name() : "UNEVALUABLE")
                        .consistencyStatus("CONSISTENT")
                        .overallAssessment(isEmpVerified ? "CONSISTENT_EVIDENCE" : "LIMITED_EVIDENCE")
                        .reasonCodes(java.util.List.of(isEmpVerified ? "COMPANY_VERIFIED_BY_AUTHORITY" : "COMPANY_UNVERIFIED"))
                        .evaluatedAt(java.time.LocalDateTime.now())
                        .policyVersion("v15.0-trust-consistency")
                        .build();

        // Module 16 — Salary Disclosure, Compensation Range, Currency & Negotiability Standardization
        com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl defaultCompensationService =
                new com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl();
        com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensationDto =
                defaultCompensationService.resolveCompensation(entity, true);

        // Module 17 — Employment Type, Work Mode, Workplace Location & Working Conditions Integration
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceServiceImpl defaultWorkplaceService =
                new com.hyrrapp.modules.jobs.workplace.JobWorkplaceServiceImpl();
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceDto =
                defaultWorkplaceService.resolveWorkplaceArrangement(entity);

        // Module 18 — Benefits, Experience Requirements, Qualifications & Job Requirement Completeness
        com.hyrrapp.modules.jobs.requirements.JobRequirementsServiceImpl defaultRequirementsService =
                new com.hyrrapp.modules.jobs.requirements.JobRequirementsServiceImpl();
        com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsDto =
                defaultRequirementsService.resolveRequirements(entity);

        // Module 19 — Missing, Unavailable, Unverified & Conflicting Job Information Handling
        com.hyrrapp.modules.jobs.information.JobInformationHandlingServiceImpl defaultInfoService =
                new com.hyrrapp.modules.jobs.information.JobInformationHandlingServiceImpl();
        com.hyrrapp.modules.jobs.information.JobInformationHandlingDto infoDto =
                defaultInfoService.evaluateInformationHandling(entity, true);

        return JobResponse.builder()
                .id(entity.getId())
                .reqCode(formatReqCode(entity.getId()))
                .companyId(entity.getCompanyId())
                .company(entity.getCompany())
                .companyDomain(entity.getCompanyDomain())
                .title(entity.getTitle())
                .subtitle(entity.getSubtitle())
                .department(entity.getDepartment())
                .location(entity.getLocation())
                .workMode(workMode)
                .employmentType(entity.getEmploymentType())
                .experienceLevel(entity.getExperienceLevel())
                .salaryRange(salaryRange)
                .salaryMin(salaryMin)
                .salaryMax(salaryMax)
                .currency(entity.getCurrency() != null ? entity.getCurrency() : "INR")
                .payPeriod(entity.getPayPeriod() != null ? entity.getPayPeriod() : "ANNUAL")
                .compensationType(entity.getCompensationType() != null ? entity.getCompensationType() : "RANGE")
                .isSalaryNegotiable(Boolean.TRUE.equals(entity.getIsSalaryNegotiable()))
                .isSalaryDisclosed(disclosed)
                .status(entity.getStatus() != null ? entity.getStatus().toUpperCase() : "ACTIVE")
                .openingsCount(entity.getOpeningsCount() != null ? entity.getOpeningsCount() : 1)
                .applicationsCount(entity.getApplicationsCount() != null ? entity.getApplicationsCount() : 0)
                .viewsCount(entity.getViewsCount() != null ? entity.getViewsCount() : 0)
                .savedCount(entity.getSavedCount() != null ? entity.getSavedCount() : 0)
                .assignedRecruiterId(entity.getAssignedRecruiterId())
                .assignedRecruiterName(entity.getAssignedRecruiterName())
                .assignedHiringManagerId(entity.getAssignedHiringManagerId())
                .assignedHiringManagerName(entity.getAssignedHiringManagerName())
                .description(entity.getDescription())
                .responsibilities(entity.getResponsibilities())
                .skills(skills)
                .requiredSkills(entity.getRequiredSkills())
                .preferredSkills(entity.getPreferredSkills())
                .requiredQualifications(entity.getRequiredQualifications())
                .preferredQualifications(entity.getPreferredQualifications())
                .minExperienceYears(entity.getMinExperienceYears())
                .maxExperienceYears(entity.getMaxExperienceYears())
                .experienceRangeFormatted(entity.getFormattedExperienceRange())
                .educationRequirement(entity.getEducationRequirement())
                .certificationsRequirement(entity.getCertificationsRequirement())
                .benefits(entity.getBenefits())
                .customFields(entity.getCustomFields())
                .hasScreeningQuestions(Boolean.TRUE.equals(entity.getHasScreeningQuestions()) || entity.getDynamicFormId() != null)
                .requirements(skills)
                .postedBy(entity.getPostedBy())
                .contactEmail(entity.getContactEmail())
                .notificationEmail(entity.getNotificationEmail())
                .applicationDeadline(entity.getApplicationDeadline())
                .requireResume(entity.getRequireResume() != null ? entity.getRequireResume() : true)
                .autoReply(entity.getAutoReply() != null ? entity.getAutoReply() : true)
                .dynamicFormId(entity.getDynamicFormId())
                .formVersion(entity.getFormVersion())
                .version(entity.getVersion())
                .userId(entity.getUserId())
                .publishedAt(entity.getPublishedAt())
                .expiresAt(entity.getExpiresAt())
                .scheduledPublishAt(entity.getScheduledPublishAt())
                .closedAt(entity.getClosedAt())
                .closeReason(entity.getCloseReason())
                .pausedAt(entity.getPausedAt())
                .approvalStatus(entity.getApprovalStatus())
                .approvalNotes(entity.getApprovalNotes())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .isFeatured(Boolean.TRUE.equals(entity.getIsFeatured()))
                .promotionTier(entity.getPromotionTier())
                .promotionExpiresAt(entity.getPromotionExpiresAt())
                .hasActivePromotion(entity.hasActivePromotion())
                .categoryId(entity.getCategoryId())
                .locationId(entity.getLocationId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdOnFormatted(formattedDate)
                .employerVerified(isEmpVerified)
                .employerVerificationStatus(employerVerifStatus)
                .jobAuthenticityStatus(jobAuthStatus)
                .trustBadgeLabel(trustLabel)
                .informationQuality(qualityDto)
                .trustAssessment(trustAssessmentDto)
                .compensation(compensationDto)
                .workplaceArrangement(workplaceDto)
                .requirementsSummary(requirementsDto)
                .informationHandling(infoDto)
                .build();
    }

    public static JobPosting toEntity(JobCreateRequest req) {
        if (req == null) return null;

        String domain = req.getCompanyDomain();
        if ((domain == null || domain.isBlank()) && req.getCompany() != null) {
            domain = req.getCompany().toLowerCase().replaceAll("[^a-z0-9]", "") + ".com";
        }

        String skills = req.getSkills() != null && !req.getSkills().isBlank()
                ? req.getSkills()
                : req.getRequirements();

        return JobPosting.builder()
                .companyId(req.getCompanyId())
                .company(req.getCompany())
                .companyDomain(domain)
                .title(req.getTitle())
                .subtitle(req.getSubtitle())
                .department(req.getDepartment())
                .location(req.getLocation())
                .workMode(req.getWorkMode() != null ? req.getWorkMode() : "On-site")
                .employmentType(req.getEmploymentType())
                .experienceLevel(req.getExperienceLevel())
                .openingsCount(req.getOpeningsCount() != null ? req.getOpeningsCount() : 1)
                .salaryRange(req.getSalaryRange())
                .salaryMin(req.getSalaryMin())
                .salaryMax(req.getSalaryMax())
                .currency(req.getCurrency() != null ? req.getCurrency() : "INR")
                .payPeriod(req.getPayPeriod() != null ? req.getPayPeriod() : "ANNUAL")
                .compensationType(req.getCompensationType() != null ? req.getCompensationType() : "RANGE")
                .isSalaryNegotiable(Boolean.TRUE.equals(req.getIsSalaryNegotiable()))
                .isSalaryDisclosed(!Boolean.FALSE.equals(req.getIsSalaryDisclosed()))
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().toUpperCase() : "ACTIVE")
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .description(req.getDescription())
                .responsibilities(req.getResponsibilities())
                .skills(skills)
                .requiredSkills(req.getRequiredSkills())
                .preferredSkills(req.getPreferredSkills())
                .requiredQualifications(req.getRequiredQualifications())
                .preferredQualifications(req.getPreferredQualifications())
                .minExperienceYears(req.getMinExperienceYears())
                .maxExperienceYears(req.getMaxExperienceYears())
                .educationRequirement(req.getEducationRequirement())
                .certificationsRequirement(req.getCertificationsRequirement())
                .benefits(req.getBenefits())
                .customFields(req.getCustomFields())
                .hasScreeningQuestions(Boolean.TRUE.equals(req.getHasScreeningQuestions()) || (req.getScreeningQuestions() != null && !req.getScreeningQuestions().isEmpty()))
                .postedBy(req.getPostedBy())
                .contactEmail(req.getContactEmail())
                .notificationEmail(req.getNotificationEmail())
                .applicationDeadline(req.getApplicationDeadline())
                .requireResume(req.getRequireResume() != null ? req.getRequireResume() : true)
                .autoReply(req.getAutoReply() != null ? req.getAutoReply() : true)
                .dynamicFormId(req.getDynamicFormId())
                .formVersion(req.getFormVersion())
                .assignedRecruiterId(req.getAssignedRecruiterId())
                .assignedRecruiterName(req.getAssignedRecruiterName())
                .assignedHiringManagerId(req.getAssignedHiringManagerId())
                .assignedHiringManagerName(req.getAssignedHiringManagerName())
                .categoryId(req.getCategoryId())
                .locationId(req.getLocationId())
                .userId(req.getUserId())
                .publishedAt(req.getPublishedAt())
                .expiresAt(req.getExpiresAt())
                .build();
    }

    public static JobPosting toEntity(JobCreateRequest req, Long companyId, String companyName, String postedBy) {
        if (req == null) return null;
        if (companyId != null) req.setCompanyId(companyId);
        if (companyName != null && !companyName.isBlank()) req.setCompany(companyName);
        if (postedBy != null && !postedBy.isBlank()) req.setPostedBy(postedBy);
        return toEntity(req);
    }

    public static void updateEntity(JobPosting entity, JobUpdateRequest req) {
        if (entity == null || req == null) return;

        if (req.getTitle() != null && !req.getTitle().isBlank()) entity.setTitle(req.getTitle());
        if (req.getSubtitle() != null) entity.setSubtitle(req.getSubtitle());
        if (req.getDepartment() != null && !req.getDepartment().isBlank()) entity.setDepartment(req.getDepartment());
        if (req.getLocation() != null && !req.getLocation().isBlank()) entity.setLocation(req.getLocation());
        if (req.getWorkMode() != null && !req.getWorkMode().isBlank()) entity.setWorkMode(req.getWorkMode());
        if (req.getEmploymentType() != null && !req.getEmploymentType().isBlank()) entity.setEmploymentType(req.getEmploymentType());
        if (req.getExperienceLevel() != null) entity.setExperienceLevel(req.getExperienceLevel());
        if (req.getOpeningsCount() != null) entity.setOpeningsCount(req.getOpeningsCount());

        if (req.getSalaryMin() != null) entity.setSalaryMin(req.getSalaryMin());
        if (req.getSalaryMax() != null) entity.setSalaryMax(req.getSalaryMax());
        if (req.getCurrency() != null && !req.getCurrency().isBlank()) entity.setCurrency(req.getCurrency());
        if (req.getPayPeriod() != null && !req.getPayPeriod().isBlank()) entity.setPayPeriod(req.getPayPeriod());
        if (req.getCompensationType() != null && !req.getCompensationType().isBlank()) entity.setCompensationType(req.getCompensationType());
        if (req.getIsSalaryNegotiable() != null) entity.setIsSalaryNegotiable(req.getIsSalaryNegotiable());
        if (req.getIsSalaryDisclosed() != null) entity.setIsSalaryDisclosed(req.getIsSalaryDisclosed());

        String salaryRange = req.getSalaryRange();
        if ((salaryRange == null || salaryRange.isBlank()) && req.getSalaryMin() != null && req.getSalaryMax() != null) {
            String curr = req.getCurrency() != null ? req.getCurrency() : "INR";
            salaryRange = String.format("%s %s - %s", curr, req.getSalaryMin(), req.getSalaryMax());
        }
        if (salaryRange != null) entity.setSalaryRange(salaryRange);

        if (req.getDescription() != null) entity.setDescription(req.getDescription());
        if (req.getResponsibilities() != null) entity.setResponsibilities(req.getResponsibilities());
        
        String newSkills = req.getSkills() != null && !req.getSkills().isBlank() ? req.getSkills() : req.getRequirements();
        if (newSkills != null) entity.setSkills(newSkills);

        if (req.getRequiredSkills() != null) entity.setRequiredSkills(req.getRequiredSkills());
        if (req.getPreferredSkills() != null) entity.setPreferredSkills(req.getPreferredSkills());
        if (req.getRequiredQualifications() != null) entity.setRequiredQualifications(req.getRequiredQualifications());
        if (req.getPreferredQualifications() != null) entity.setPreferredQualifications(req.getPreferredQualifications());
        if (req.getMinExperienceYears() != null) entity.setMinExperienceYears(req.getMinExperienceYears());
        if (req.getMaxExperienceYears() != null) entity.setMaxExperienceYears(req.getMaxExperienceYears());
        if (req.getEducationRequirement() != null) entity.setEducationRequirement(req.getEducationRequirement());
        if (req.getCertificationsRequirement() != null) entity.setCertificationsRequirement(req.getCertificationsRequirement());
        if (req.getBenefits() != null) entity.setBenefits(req.getBenefits());
        if (req.getCustomFields() != null) entity.setCustomFields(req.getCustomFields());
        if (req.getHasScreeningQuestions() != null) {
            entity.setHasScreeningQuestions(req.getHasScreeningQuestions());
        } else if (req.getScreeningQuestions() != null && !req.getScreeningQuestions().isEmpty()) {
            entity.setHasScreeningQuestions(true);
        }

        if (req.getContactEmail() != null) entity.setContactEmail(req.getContactEmail());
        if (req.getNotificationEmail() != null) entity.setNotificationEmail(req.getNotificationEmail());
        if (req.getApplicationDeadline() != null) entity.setApplicationDeadline(req.getApplicationDeadline());
        if (req.getStatus() != null && !req.getStatus().isBlank()) entity.setStatus(req.getStatus().toUpperCase());
        if (req.getRequireResume() != null) entity.setRequireResume(req.getRequireResume());
        if (req.getAutoReply() != null) entity.setAutoReply(req.getAutoReply());
        if (req.getDynamicFormId() != null) entity.setDynamicFormId(req.getDynamicFormId());
        if (req.getFormVersion() != null) entity.setFormVersion(req.getFormVersion());
        if (req.getAssignedRecruiterId() != null) entity.setAssignedRecruiterId(req.getAssignedRecruiterId());
        if (req.getAssignedRecruiterName() != null) entity.setAssignedRecruiterName(req.getAssignedRecruiterName());
        if (req.getAssignedHiringManagerId() != null) entity.setAssignedHiringManagerId(req.getAssignedHiringManagerId());
        if (req.getAssignedHiringManagerName() != null) entity.setAssignedHiringManagerName(req.getAssignedHiringManagerName());
        if (req.getCategoryId() != null) entity.setCategoryId(req.getCategoryId());
        if (req.getLocationId() != null) entity.setLocationId(req.getLocationId());
        // System & ownership metadata are immutable (id, companyId, userId, createdAt, postedBy)
        if (req.getPublishedAt() != null) entity.setPublishedAt(req.getPublishedAt());
        if (req.getExpiresAt() != null) entity.setExpiresAt(req.getExpiresAt());
    }

    // Compatibility adapter methods

    public static CompanyJobDto toCompanyJobDto(JobPosting entity) {
        if (entity == null) return null;
        return toCompanyJobDto(toResponse(entity));
    }

    public static CompanyJobDto toCompanyJobDto(JobResponse r) {
        if (r == null) return null;
        return CompanyJobDto.builder()
                .id(r.getId())
                .reqCode(r.getReqCode())
                .title(r.getTitle())
                .department(r.getDepartment())
                .location(r.getLocation())
                .workMode(r.getWorkMode())
                .employmentType(r.getEmploymentType())
                .experienceLevel(r.getExperienceLevel())
                .openingsCount(r.getOpeningsCount())
                .applicationsCount(r.getApplicationsCount())
                .status(r.getStatus())
                .createdOnFormatted(r.getCreatedOnFormatted())
                .createdAt(r.getCreatedAt())
                .salaryRange(r.getSalaryRange())
                .currency(r.getCurrency())
                .description(r.getDescription())
                .responsibilities(r.getResponsibilities())
                .requirements(r.getRequirements())
                .postedBy(r.getPostedBy())
                .contactEmail(r.getContactEmail())
                .dynamicFormId(r.getDynamicFormId())
                .formVersion(r.getFormVersion())
                .version(r.getVersion())
                .build();
    }

    public static JobCreateRequest fromCompanyJobDto(CompanyJobDto dto) {
        return fromCompanyJobDto(dto, null, null);
    }

    public static JobCreateRequest fromCompanyJobDto(CompanyJobDto dto, Long companyId, String companyName) {
        if (dto == null) return null;
        return JobCreateRequest.builder()
                .companyId(companyId)
                .company(companyName)
                .title(dto.getTitle())
                .department(dto.getDepartment())
                .location(dto.getLocation())
                .workMode(dto.getWorkMode() != null ? dto.getWorkMode() : "On-site")
                .employmentType(dto.getEmploymentType() != null ? dto.getEmploymentType() : "Full-time")
                .experienceLevel(dto.getExperienceLevel() != null ? dto.getExperienceLevel() : "Mid-level")
                .openingsCount(dto.getOpeningsCount() != null ? dto.getOpeningsCount() : 1)
                .salaryRange(dto.getSalaryRange())
                .currency(dto.getCurrency() != null ? dto.getCurrency() : "INR")
                .salaryMin(dto.getSalaryMin() != null ? BigDecimal.valueOf(dto.getSalaryMin()) : null)
                .salaryMax(dto.getSalaryMax() != null ? BigDecimal.valueOf(dto.getSalaryMax()) : null)
                .displaySalary(dto.getDisplaySalary())
                .description(dto.getDescription())
                .responsibilities(dto.getResponsibilities())
                .requirements(dto.getRequirements())
                .skills(dto.getRequirements())
                .postedBy(dto.getPostedBy())
                .contactEmail(dto.getContactEmail())
                .status(dto.getStatus() != null ? dto.getStatus() : "ACTIVE")
                .dynamicFormId(dto.getDynamicFormId())
                .formVersion(dto.getFormVersion())
                .build();
    }

    public static SuperAdminJobResponse toSuperAdminJobResponse(JobPosting entity) {
        if (entity == null) return null;
        return toSuperAdminJobResponse(toResponse(entity));
    }

    public static SuperAdminJobResponse toSuperAdminJobResponse(JobResponse r) {
        if (r == null) return null;
        return SuperAdminJobResponse.builder()
                .id(r.getId())
                .title(r.getTitle())
                .subtitle(r.getSubtitle())
                .company(r.getCompany())
                .companyDomain(r.getCompanyDomain())
                .location(r.getLocation())
                .employmentType(r.getEmploymentType())
                .department(r.getDepartment())
                .experienceLevel(r.getExperienceLevel())
                .applicationDeadline(r.getApplicationDeadline())
                .notificationEmail(r.getNotificationEmail())
                .requireResume(r.getRequireResume())
                .autoReply(r.getAutoReply())
                .status(r.getStatus())
                .applicationsCount(r.getApplicationsCount())
                .description(r.getDescription())
                .salaryRange(r.getSalaryRange())
                .responsibilities(r.getResponsibilities())
                .postedBy(r.getPostedBy())
                .openingsCount(r.getOpeningsCount())
                .contactEmail(r.getContactEmail())
                .skills(r.getSkills())
                .viewsCount(r.getViewsCount())
                .savedCount(r.getSavedCount())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }

    public static JobPosting toEntity(JobDraftRequest req) {
        if (req == null) return null;

        String domain = req.getCompanyDomain();
        if ((domain == null || domain.isBlank()) && req.getCompany() != null) {
            domain = req.getCompany().toLowerCase().replaceAll("[^a-z0-9]", "") + ".com";
        }

        String skills = req.getSkills() != null && !req.getSkills().isBlank()
                ? req.getSkills()
                : req.getRequirements();

        String title = (req.getTitle() != null && !req.getTitle().isBlank())
                ? req.getTitle().trim()
                : "Untitled Draft";

        String salaryRange = req.getSalaryRange();
        if ((salaryRange == null || salaryRange.isBlank()) && req.getSalaryMin() != null && req.getSalaryMax() != null) {
            String curr = req.getCurrency() != null ? req.getCurrency() : "INR";
            salaryRange = String.format("%s %s - %s", curr, req.getSalaryMin(), req.getSalaryMax());
        }

        return JobPosting.builder()
                .companyId(req.getCompanyId())
                .company(req.getCompany())
                .companyDomain(domain)
                .title(title)
                .subtitle(req.getSubtitle())
                .department(req.getDepartment())
                .location(req.getLocation())
                .workMode(req.getWorkMode() != null ? req.getWorkMode() : "On-site")
                .employmentType(req.getEmploymentType())
                .experienceLevel(req.getExperienceLevel())
                .openingsCount(req.getOpeningsCount() != null ? req.getOpeningsCount() : 1)
                .salaryRange(salaryRange)
                .salaryMin(req.getSalaryMin())
                .salaryMax(req.getSalaryMax())
                .currency(req.getCurrency() != null ? req.getCurrency() : "INR")
                .payPeriod(req.getPayPeriod() != null ? req.getPayPeriod() : "ANNUAL")
                .compensationType(req.getCompensationType() != null ? req.getCompensationType() : "RANGE")
                .isSalaryNegotiable(Boolean.TRUE.equals(req.getIsSalaryNegotiable()))
                .isSalaryDisclosed(!Boolean.FALSE.equals(req.getIsSalaryDisclosed()))
                .status("DRAFT")
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .description(req.getDescription())
                .responsibilities(req.getResponsibilities())
                .skills(skills)
                .requiredSkills(req.getRequiredSkills())
                .preferredSkills(req.getPreferredSkills())
                .requiredQualifications(req.getRequiredQualifications())
                .preferredQualifications(req.getPreferredQualifications())
                .minExperienceYears(req.getMinExperienceYears())
                .maxExperienceYears(req.getMaxExperienceYears())
                .educationRequirement(req.getEducationRequirement())
                .certificationsRequirement(req.getCertificationsRequirement())
                .benefits(req.getBenefits())
                .customFields(req.getCustomFields())
                .hasScreeningQuestions(req.getScreeningQuestions() != null && !req.getScreeningQuestions().isEmpty())
                .postedBy(req.getPostedBy())
                .contactEmail(req.getContactEmail())
                .notificationEmail(req.getNotificationEmail())
                .applicationDeadline(req.getApplicationDeadline())
                .requireResume(req.getRequireResume() != null ? req.getRequireResume() : true)
                .autoReply(req.getAutoReply() != null ? req.getAutoReply() : true)
                .dynamicFormId(req.getDynamicFormId())
                .formVersion(req.getFormVersion())
                .categoryId(req.getCategoryId())
                .locationId(req.getLocationId())
                .userId(req.getUserId())
                .build();
    }

    public static void updateEntity(JobPosting entity, JobDraftRequest req) {
        if (entity == null || req == null) return;

        if (req.getTitle() != null && !req.getTitle().isBlank()) entity.setTitle(req.getTitle().trim());
        if (req.getSubtitle() != null) entity.setSubtitle(req.getSubtitle());
        if (req.getDepartment() != null) entity.setDepartment(req.getDepartment());
        if (req.getLocation() != null) entity.setLocation(req.getLocation());
        if (req.getWorkMode() != null && !req.getWorkMode().isBlank()) entity.setWorkMode(req.getWorkMode());
        if (req.getEmploymentType() != null) entity.setEmploymentType(req.getEmploymentType());
        if (req.getExperienceLevel() != null) entity.setExperienceLevel(req.getExperienceLevel());
        if (req.getOpeningsCount() != null) entity.setOpeningsCount(req.getOpeningsCount());

        if (req.getSalaryMin() != null) entity.setSalaryMin(req.getSalaryMin());
        if (req.getSalaryMax() != null) entity.setSalaryMax(req.getSalaryMax());
        if (req.getCurrency() != null && !req.getCurrency().isBlank()) entity.setCurrency(req.getCurrency());
        if (req.getPayPeriod() != null && !req.getPayPeriod().isBlank()) entity.setPayPeriod(req.getPayPeriod());
        if (req.getCompensationType() != null && !req.getCompensationType().isBlank()) entity.setCompensationType(req.getCompensationType());
        if (req.getIsSalaryNegotiable() != null) entity.setIsSalaryNegotiable(req.getIsSalaryNegotiable());
        if (req.getIsSalaryDisclosed() != null) entity.setIsSalaryDisclosed(req.getIsSalaryDisclosed());

        String salaryRange = req.getSalaryRange();
        if ((salaryRange == null || salaryRange.isBlank()) && req.getSalaryMin() != null && req.getSalaryMax() != null) {
            String curr = req.getCurrency() != null ? req.getCurrency() : "INR";
            salaryRange = String.format("%s %s - %s", curr, req.getSalaryMin(), req.getSalaryMax());
        }
        if (salaryRange != null) entity.setSalaryRange(salaryRange);

        if (req.getDescription() != null) entity.setDescription(req.getDescription());
        if (req.getResponsibilities() != null) entity.setResponsibilities(req.getResponsibilities());
        if (req.getSkills() != null) entity.setSkills(req.getSkills());
        else if (req.getRequirements() != null) entity.setSkills(req.getRequirements());

        if (req.getRequiredSkills() != null) entity.setRequiredSkills(req.getRequiredSkills());
        if (req.getPreferredSkills() != null) entity.setPreferredSkills(req.getPreferredSkills());
        if (req.getRequiredQualifications() != null) entity.setRequiredQualifications(req.getRequiredQualifications());
        if (req.getPreferredQualifications() != null) entity.setPreferredQualifications(req.getPreferredQualifications());
        if (req.getMinExperienceYears() != null) entity.setMinExperienceYears(req.getMinExperienceYears());
        if (req.getMaxExperienceYears() != null) entity.setMaxExperienceYears(req.getMaxExperienceYears());
        if (req.getEducationRequirement() != null) entity.setEducationRequirement(req.getEducationRequirement());
        if (req.getCertificationsRequirement() != null) entity.setCertificationsRequirement(req.getCertificationsRequirement());
        if (req.getBenefits() != null) entity.setBenefits(req.getBenefits());
        if (req.getCustomFields() != null) entity.setCustomFields(req.getCustomFields());
        if (req.getScreeningQuestions() != null && !req.getScreeningQuestions().isEmpty()) {
            entity.setHasScreeningQuestions(true);
        }

        if (req.getContactEmail() != null) entity.setContactEmail(req.getContactEmail());
        if (req.getNotificationEmail() != null) entity.setNotificationEmail(req.getNotificationEmail());
        if (req.getApplicationDeadline() != null) entity.setApplicationDeadline(req.getApplicationDeadline());
        if (req.getRequireResume() != null) entity.setRequireResume(req.getRequireResume());
        if (req.getAutoReply() != null) entity.setAutoReply(req.getAutoReply());
        if (req.getCategoryId() != null) entity.setCategoryId(req.getCategoryId());
        if (req.getLocationId() != null) entity.setLocationId(req.getLocationId());
        if (req.getDynamicFormId() != null) entity.setDynamicFormId(req.getDynamicFormId());
        if (req.getFormVersion() != null) entity.setFormVersion(req.getFormVersion());
    }

    public static JobPromotionResponse toPromotionResponse(com.hyrrapp.modules.jobs.entity.JobPromotion entity, String jobTitle) {
        if (entity == null) return null;
        boolean active = entity.isActive(java.time.LocalDateTime.now());
        return JobPromotionResponse.builder()
                .id(entity.getId())
                .jobId(entity.getJobId())
                .jobTitle(jobTitle)
                .accountType(entity.getAccountType())
                .userId(entity.getUserId())
                .companyId(entity.getCompanyId())
                .promotionTier(entity.getPromotionTier() != null ? entity.getPromotionTier().name() : "FEATURED")
                .promotionTierDisplayName(entity.getPromotionTier() != null ? entity.getPromotionTier().getDisplayName() : "Featured Listing")
                .status(entity.getStatus() != null ? entity.getStatus().name() : "ACTIVE")
                .scheduledStartAt(entity.getScheduledStartAt())
                .activatedAt(entity.getActivatedAt())
                .expiresAt(entity.getExpiresAt())
                .cancelledAt(entity.getCancelledAt())
                .cancelledBy(entity.getCancelledBy())
                .cancelReason(entity.getCancelReason())
                .impressionsCount(entity.getImpressionsCount() != null ? entity.getImpressionsCount() : 0)
                .clicksCount(entity.getClicksCount() != null ? entity.getClicksCount() : 0)
                .applicationsCount(entity.getApplicationsCount() != null ? entity.getApplicationsCount() : 0)
                .isActive(active)
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }
}
