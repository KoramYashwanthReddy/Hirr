package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.FinalHiringReadinessStatus;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireWorkflowDto {

    private Long id;
    private Long companyId;
    private Long applicationId;
    private Long candidateId;
    private Long offerId;
    private Integer offerVersion;
    private PreHireWorkflowStatus status;
    private FinalHiringReadinessStatus readinessStatus;
    private Integer totalCases;
    private Integer verifiedCases;
    private Integer waivedCases;
    private Integer failedCases;
    private Integer pendingCases;
    private LocalDate targetStartDate;
    private String notes;
    private LocalDateTime completedAt;
    private LocalDateTime confirmedAt;
    private Long confirmedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<PreHireVerificationCaseDto> cases;
}

