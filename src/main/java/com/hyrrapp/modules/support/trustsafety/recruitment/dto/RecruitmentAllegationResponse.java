package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentAllegationResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String allegationCategory;
    private String description;
    private Long targetJobId;
    private Long targetCompanyId;
    private Long sourceReportId;
    private Boolean isPaymentRequested;
    private BigDecimal reportedPaymentAmount;
    private String reportedPaymentCurrency;
    private String reportedPaymentPurpose;
    private String allegationStatus;
    private String supportingEvidenceNotes;
    private String contradictingEvidenceNotes;
    private String investigatorConclusion;
    private String createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

