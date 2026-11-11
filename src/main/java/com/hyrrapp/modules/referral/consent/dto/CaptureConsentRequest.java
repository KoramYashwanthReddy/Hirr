package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.model.CaptureMethod;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CaptureConsentRequest {

    @NotNull(message = "consentPurpose is required")
    private ConsentPurpose consentPurpose;

    private Long applicationId;

    private Long referralSubmissionId;

    private Long companyId;

    @Builder.Default
    private String policyVersion = "v1";

    @Builder.Default
    private String noticeVersion = "v1";

    @Size(max = 64)
    private String presentedTextHash;

    private String presentedTextSnapshot;

    @Builder.Default
    private CaptureMethod captureMethod = CaptureMethod.WEB_FORM_AFFIRMATIVE;

    @Size(max = 128)
    private String idempotencyKey;
}

