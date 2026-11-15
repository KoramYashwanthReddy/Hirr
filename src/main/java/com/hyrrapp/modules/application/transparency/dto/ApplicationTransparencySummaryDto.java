package com.hyrrapp.modules.application.transparency.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationTransparencySummaryDto {

    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private Long companyId;
    private ApplicationStatus canonicalStatus;
    private String statusTitle;
    private String statusExplanation;
    private String expectedNextStep;
    private ResponseCommitmentDto activeCommitment;
    private List<ResponseCommitmentDto> commitmentHistory;
    private List<CandidateTimelineEventDto> timeline;
    private CandidatePermittedActionsDto permittedActions;
    private LocalDate appliedDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String location;
    private String employmentType;
    private BigDecimal salary;
    private String formattedSalary;
    private Long resumeDocumentId;
    private Map<String, Object> formAnswers;
    private boolean isTerminal;

    // ─── MODULE 40 NEXT STEPS, DEADLINES & DATA TRANSPARENCY EXTENSIONS ───
    private List<ApplicationNextStepDto> nextSteps;
    private List<ApplicationDeadlineDto> deadlines;
    private ApplicationDeadlineDto primaryDeadline;
    private Boolean hasConfirmedDeadlines;
    private JobResponsivenessSignalDto historicalResponsiveness;
    private List<DataProvenanceIndicatorDto> provenanceIndicators;
}

