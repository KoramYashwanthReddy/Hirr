package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobApplicationResponse {

    private Long id;
    private String companyName;
    private String jobTitle;
    private String jobUrl;
    private String location;
    private EmploymentType employmentType;
    private BigDecimal salary;
    private LocalDate appliedDate;
    private ApplicationStatus status;
    private String notes;
    private String applicantName;
    private String applicantEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static JobApplicationResponse fromEntity(JobApplication application) {
        if (application == null) {
            return null;
        }
        com.hyrrapp.modules.auth.entity.User u = application.getUser();
        String name = null;
        String email = null;
        if (u != null) {
            email = u.getEmail();
            if (u.getName() != null && !u.getName().isBlank()) {
                name = u.getName();
            } else if (u.getFirstName() != null) {
                name = (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim();
            }
        }
        return JobApplicationResponse.builder()
                .id(application.getId())
                .applicantName(name)
                .applicantEmail(email)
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
}
