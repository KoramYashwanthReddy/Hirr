package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.superadmin.dto.CreateJobRequest;
import com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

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
        if (entity == null) return null;

        String skills = entity.getSkills();
        String formattedDate = entity.getCreatedAt() != null ? entity.getCreatedAt().format(DATE_FORMATTER) : null;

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
                .workMode(entity.getEmploymentType() != null && entity.getEmploymentType().toLowerCase().contains("remote") ? "Remote" : "On-site")
                .employmentType(entity.getEmploymentType())
                .experienceLevel(entity.getExperienceLevel())
                .salaryRange(entity.getSalaryRange())
                .currency("INR")
                .status(entity.getStatus() != null ? entity.getStatus().toUpperCase() : "ACTIVE")
                .openingsCount(entity.getOpeningsCount() != null ? entity.getOpeningsCount() : 1)
                .applicationsCount(entity.getApplicationsCount() != null ? entity.getApplicationsCount() : 0)
                .viewsCount(entity.getViewsCount() != null ? entity.getViewsCount() : 0)
                .savedCount(entity.getSavedCount() != null ? entity.getSavedCount() : 0)
                .description(entity.getDescription())
                .responsibilities(entity.getResponsibilities())
                .skills(skills)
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
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdOnFormatted(formattedDate)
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
                .employmentType(req.getEmploymentType())
                .experienceLevel(req.getExperienceLevel())
                .openingsCount(req.getOpeningsCount() != null ? req.getOpeningsCount() : 1)
                .salaryRange(req.getSalaryRange())
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().toUpperCase() : "ACTIVE")
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .description(req.getDescription())
                .responsibilities(req.getResponsibilities())
                .skills(skills)
                .postedBy(req.getPostedBy())
                .contactEmail(req.getContactEmail())
                .notificationEmail(req.getNotificationEmail())
                .applicationDeadline(req.getApplicationDeadline())
                .requireResume(req.getRequireResume() != null ? req.getRequireResume() : true)
                .autoReply(req.getAutoReply() != null ? req.getAutoReply() : true)
                .dynamicFormId(req.getDynamicFormId())
                .formVersion(req.getFormVersion())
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
        if (req.getEmploymentType() != null && !req.getEmploymentType().isBlank()) entity.setEmploymentType(req.getEmploymentType());
        if (req.getExperienceLevel() != null) entity.setExperienceLevel(req.getExperienceLevel());
        if (req.getOpeningsCount() != null) entity.setOpeningsCount(req.getOpeningsCount());
        if (req.getSalaryRange() != null) entity.setSalaryRange(req.getSalaryRange());
        if (req.getDescription() != null) entity.setDescription(req.getDescription());
        if (req.getResponsibilities() != null) entity.setResponsibilities(req.getResponsibilities());
        
        String newSkills = req.getSkills() != null && !req.getSkills().isBlank() ? req.getSkills() : req.getRequirements();
        if (newSkills != null) entity.setSkills(newSkills);

        if (req.getContactEmail() != null) entity.setContactEmail(req.getContactEmail());
        if (req.getNotificationEmail() != null) entity.setNotificationEmail(req.getNotificationEmail());
        if (req.getApplicationDeadline() != null) entity.setApplicationDeadline(req.getApplicationDeadline());
        if (req.getStatus() != null && !req.getStatus().isBlank()) entity.setStatus(req.getStatus().toUpperCase());
        if (req.getRequireResume() != null) entity.setRequireResume(req.getRequireResume());
        if (req.getAutoReply() != null) entity.setAutoReply(req.getAutoReply());
        if (req.getDynamicFormId() != null) entity.setDynamicFormId(req.getDynamicFormId());
        if (req.getFormVersion() != null) entity.setFormVersion(req.getFormVersion());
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
                .salaryMin(dto.getSalaryMin())
                .salaryMax(dto.getSalaryMax())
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
}
