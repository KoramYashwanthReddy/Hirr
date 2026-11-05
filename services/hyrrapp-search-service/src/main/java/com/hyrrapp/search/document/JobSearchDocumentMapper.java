package com.hyrrapp.search.document;

import com.hyrrapp.search.model.JobSearchProjection;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class JobSearchDocumentMapper implements SearchDocumentMapper<JobSearchProjection> {

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.JOB;
    }

    @Override
    public SearchDocumentEnvelope toDocument(JobSearchProjection job) {
        Objects.requireNonNull(job, "JobSearchProjection must not be null");
        Objects.requireNonNull(job.getId(), "Job id must not be null");

        String docId = SearchDocumentId.of(SearchEntityType.JOB, job.getId()).getValue();

        List<String> skillList = parseSkills(job.getSkills());
        String skillsText = String.join(" ", skillList);

        StringBuilder contentBuilder = new StringBuilder();
        if (job.getTitle() != null) contentBuilder.append(job.getTitle()).append(" ");
        if (job.getCompanyName() != null) contentBuilder.append(job.getCompanyName()).append(" ");
        if (job.getLocation() != null) contentBuilder.append(job.getLocation()).append(" ");
        if (job.getDepartment() != null) contentBuilder.append(job.getDepartment()).append(" ");
        if (!skillsText.isEmpty()) contentBuilder.append(skillsText).append(" ");
        if (job.getDescription() != null) contentBuilder.append(job.getDescription());

        String status = job.getStatus() != null ? job.getStatus().toUpperCase() : "ACTIVE";
        SearchVisibility visibility = resolveVisibility(status);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id(docId)
                .entityType(SearchEntityType.JOB)
                .sourceId(job.getId())
                .companyId(job.getCompanyId())
                .schemaVersion(SearchDocumentEnvelope.CURRENT_SCHEMA_VERSION)
                .title(job.getTitle() != null && !job.getTitle().isBlank() ? job.getTitle().trim() : "Untitled Position")
                .content(contentBuilder.toString().trim())
                .visibility(visibility)
                .sourceUpdatedAt(job.getUpdatedAt() != null ? job.getUpdatedAt() : job.getPostedAt())
                .build();

        envelope.addAttribute("companyName", job.getCompanyName() != null ? job.getCompanyName().trim() : "");
        envelope.addAttribute("workMode", job.getWorkMode() != null ? job.getWorkMode().trim() : "");
        envelope.addAttribute("employmentType", job.getEmploymentType() != null ? job.getEmploymentType().trim() : "");
        envelope.addAttribute("experienceLevel", job.getExperienceLevel() != null ? job.getExperienceLevel().trim() : "");
        envelope.addAttribute("department", job.getDepartment() != null ? job.getDepartment().trim() : "");
        envelope.addAttribute("location", job.getLocation() != null ? job.getLocation().trim() : "");
        envelope.addAttribute("skills", skillList);
        envelope.addAttribute("skillsText", skillsText);
        envelope.addAttribute("salaryMin", job.getSalaryMin());
        envelope.addAttribute("salaryMax", job.getSalaryMax());
        envelope.addAttribute("currency", job.getCurrency() != null ? job.getCurrency().trim() : "INR");
        envelope.addAttribute("easyApply", Boolean.TRUE.equals(job.getEasyApply()));
        envelope.addAttribute("status", status);
        envelope.addAttribute("applicantCount", job.getApplicantCount() != null ? job.getApplicantCount() : 0);

        envelope.validate();
        return envelope;
    }

    private List<String> parseSkills(String rawSkills) {
        if (rawSkills == null || rawSkills.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(rawSkills.split("[,;]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private SearchVisibility resolveVisibility(String status) {
        return switch (status) {
            case "ACTIVE", "PUBLISHED" -> SearchVisibility.PUBLIC;
            case "DRAFT", "PENDING_APPROVAL", "PAUSED", "CLOSED", "EXPIRED" -> SearchVisibility.COMPANY_INTERNAL;
            case "ARCHIVED", "DELETED", "WITHDRAWN" -> SearchVisibility.DELETED;
            default -> SearchVisibility.COMPANY_INTERNAL;
        };
    }
}
