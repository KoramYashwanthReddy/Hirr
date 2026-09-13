package com.hyrrapp.modules.application.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.JobApplication;
import org.springframework.data.domain.Page;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class JobApplicationMapper {

    private JobApplicationMapper() {
        // Utility class
    }

    public static JobApplicationResponse toResponse(JobApplication application) {
        if (application == null) {
            return null;
        }
        return JobApplicationResponse.builder()
                .id(application.getId())
                .companyName(application.getCompanyName())
                .jobTitle(application.getJobTitle())
                .jobUrl(application.getJobUrl())
                .location(application.getLocation())
                .employmentType(application.getEmploymentType())
                .salary(application.getSalary())
                .appliedDate(application.getAppliedDate())
                .status(application.getStatus())
                .notes(application.getNotes())
                .createdAt(application.getCreatedAt())
                .updatedAt(application.getUpdatedAt())
                .build();
    }

    public static List<JobApplicationResponse> toResponseList(List<JobApplication> applications) {
        if (applications == null || applications.isEmpty()) {
            return Collections.emptyList();
        }
        return applications.stream()
                .map(JobApplicationMapper::toResponse)
                .collect(Collectors.toList());
    }

    public static PageResponse<JobApplicationResponse> toPageResponse(Page<JobApplication> page) {
        if (page == null) {
            return PageResponse.<JobApplicationResponse>builder()
                    .content(Collections.emptyList())
                    .page(0)
                    .size(0)
                    .totalElements(0)
                    .totalPages(0)
                    .first(true)
                    .last(true)
                    .build();
        }
        return PageResponse.of(page, JobApplicationMapper::toResponse);
    }
}
