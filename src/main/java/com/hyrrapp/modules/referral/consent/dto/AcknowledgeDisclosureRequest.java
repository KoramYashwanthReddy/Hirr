package com.hyrrapp.modules.referral.consent.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcknowledgeDisclosureRequest {

    @NotNull(message = "referralSubmissionId is required")
    private Long referralSubmissionId;

    private Long jobApplicationId;

    @Builder.Default
    private String disclosureNoticeVersion = "v1";

    @Size(max = 128)
    private String idempotencyKey;
}

