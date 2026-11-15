package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachReviewEvidenceRequest {

    @NotBlank(message = "Evidence title is required")
    private String evidenceTitle;

    @NotBlank(message = "Evidence type is required")
    private String evidenceType; // LOG_EXTRACT, METRICS_CHART, DASHBOARD_SCREENSHOT, CODE_DIFF, CONFIG_DIFF, POSTMORTEM_DOC, CUSTOMER_REPORT, EXTERNAL_STATUS_PAGE, TRANSCRIPT

    @NotBlank(message = "URI or location is required")
    private String uriOrLocation;

    private String fileHashSha256;

    private String confidentialityLevel; // PUBLIC, INTERNAL, RESTRICTED, CONFIDENTIAL

    private String notes;
}

