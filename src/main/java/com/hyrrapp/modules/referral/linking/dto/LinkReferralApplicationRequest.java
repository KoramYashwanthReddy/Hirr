package com.hyrrapp.modules.referral.linking.dto;

import com.hyrrapp.modules.referral.linking.model.LinkageAttributionSource;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkReferralApplicationRequest {

    @NotNull(message = "Referral submission ID is required")
    private Long referralSubmissionId;

    @NotNull(message = "Job application ID is required")
    private Long jobApplicationId;

    private Long resumeDocumentId;

    @Builder.Default
    private LinkageAttributionSource attributionSource = LinkageAttributionSource.REFERRAL_SUBMISSION;

    private String notes;
}

