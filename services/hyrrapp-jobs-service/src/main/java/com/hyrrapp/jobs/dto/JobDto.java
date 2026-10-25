package com.hyrrapp.jobs.dto;

import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.model.JobPostingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobDto {
    private Long id;
    private Long companyId;
    private Long workspaceId;
    private Long recruiterId;
    private String title;
    private String description;
    private String department;
    private String location;
    private String employmentType;
    private String workplaceType;
    private String experienceLevel;
    private BigDecimal minSalary;
    private BigDecimal maxSalary;
    private String currency;
    private String skillsRequired;
    private JobPostingStatus status;
    private Boolean isPublic;
    private Integer applicationCount;
    private Integer viewsCount;
    private Long dynamicFormId;
    private Integer formVersion;
    private Instant applicationDeadline;
    private Instant publishedAt;
    private Instant closedAt;
    private Instant archivedAt;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;

    public static JobDto fromEntity(JobPosting entity) {
        if (entity == null) return null;
        return JobDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .workspaceId(entity.getWorkspaceId())
                .recruiterId(entity.getRecruiterId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .department(entity.getDepartment())
                .location(entity.getLocation())
                .employmentType(entity.getEmploymentType())
                .workplaceType(entity.getWorkplaceType())
                .experienceLevel(entity.getExperienceLevel())
                .minSalary(entity.getMinSalary())
                .maxSalary(entity.getMaxSalary())
                .currency(entity.getCurrency())
                .skillsRequired(entity.getSkillsRequired())
                .status(entity.getStatus())
                .isPublic(entity.getIsPublic())
                .applicationCount(entity.getApplicationCount())
                .viewsCount(entity.getViewsCount())
                .dynamicFormId(entity.getDynamicFormId())
                .formVersion(entity.getFormVersion())
                .applicationDeadline(entity.getApplicationDeadline())
                .publishedAt(entity.getPublishedAt())
                .closedAt(entity.getClosedAt())
                .archivedAt(entity.getArchivedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }
}
