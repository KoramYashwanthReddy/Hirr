package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordAllegationRequest {

    @NotBlank(message = "Allegation category is required")
    private String allegationCategory; // ADVANCE_FEE_SCAM, APPLICANT_PAYMENT_REQUEST, FAKE_JOB_OFFER, MISLEADING_COMPENSATION, IMPERSONATING_EMPLOYER, SUSPICIOUS_APPLICATION_DESTINATION, CREDENTIAL_SOLICITATION, SENSITIVE_INFO_REQUEST, DECEPTIVE_COMMUNICATION, OTHER_RECRUITMENT_SCAM

    @NotBlank(message = "Description is required")
    private String description;

    private Long targetJobId;

    private Long targetCompanyId;

    private Long sourceReportId;

    private Boolean isPaymentRequested;

    private BigDecimal reportedPaymentAmount;

    private String reportedPaymentCurrency;

    private String reportedPaymentPurpose;

    private String supportingEvidenceNotes;

    private String contradictingEvidenceNotes;
}

