package com.hyrrapp.applications.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.applications.model.ApplicationStatus;
import com.hyrrapp.applications.model.EmploymentType;
import com.hyrrapp.applications.model.JobApplication;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobApplicationResponse {

    private Long id;
    private Long userId;
    private String candidateEmail;
    private String candidateName;
    private Long jobId;
    private Long companyId;
    private String companyName;
    private String jobTitle;
    private String jobUrl;
    private String location;
    private EmploymentType employmentType;
    private BigDecimal salary;
    private LocalDate appliedDate;
    private ApplicationStatus status;
    private String notes;
    private Long resumeDocumentId;
    private Long formVersionId;
    private Map<String, Object> formAnswers;
    private Instant withdrawnAt;
    private String rejectionReason;
    private Long assignedRecruiterId;
    private Instant assignedAt;
    private Long version;
    private Instant createdAt;
    private Instant updatedAt;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static JobApplicationResponse fromEntity(JobApplication app) {
        if (app == null) return null;

        Map<String, Object> answers = Collections.emptyMap();
        if (app.getFormAnswersJson() != null && !app.getFormAnswersJson().isBlank()) {
            try {
                answers = OBJECT_MAPPER.readValue(app.getFormAnswersJson(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception ignored) {
                answers = Collections.emptyMap();
            }
        }

        return JobApplicationResponse.builder()
                .id(app.getId())
                .userId(app.getUserId())
                .candidateEmail(app.getCandidateEmail())
                .candidateName(app.getCandidateName())
                .jobId(app.getJobId())
                .companyId(app.getCompanyId())
                .companyName(app.getCompanyName())
                .jobTitle(app.getJobTitle())
                .jobUrl(app.getJobUrl())
                .location(app.getLocation())
                .employmentType(app.getEmploymentType())
                .salary(app.getSalary())
                .appliedDate(app.getAppliedDate())
                .status(app.getStatus())
                .notes(app.getNotes())
                .resumeDocumentId(app.getResumeDocumentId())
                .formVersionId(app.getFormVersionId())
                .formAnswers(answers)
                .withdrawnAt(app.getWithdrawnAt())
                .rejectionReason(app.getRejectionReason())
                .assignedRecruiterId(app.getAssignedRecruiterId())
                .assignedAt(app.getAssignedAt())
                .version(app.getVersion())
                .createdAt(app.getCreatedAt())
                .updatedAt(app.getUpdatedAt())
                .build();
    }
}
