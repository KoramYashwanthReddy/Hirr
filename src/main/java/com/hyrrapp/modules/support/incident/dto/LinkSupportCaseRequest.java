package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LinkSupportCaseRequest {

    @NotBlank(message = "Case ID is required")
    private String caseId;

    @NotBlank(message = "Case reference is required")
    private String caseReference;

    private String caseTitle;

    @Builder.Default
    private String caseType = "SUPPORT_TICKET";

    private String caseStatus;
    private String casePriority;
    private String associationRationale;

    @Builder.Default
    private Boolean isPrimary = false;
}

