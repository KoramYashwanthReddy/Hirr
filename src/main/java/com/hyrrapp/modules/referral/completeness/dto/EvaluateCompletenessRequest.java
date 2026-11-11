package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.ValidationTriggerSource;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluateCompletenessRequest {
    private Long referralSubmissionId;
    private Long candidateUserId;
    private Long companyId;
    private Long jobId;
    private Long campaignId;
    private Long documentId;
    @Builder.Default
    private ValidationTriggerSource triggerSource = ValidationTriggerSource.SUBMISSION_PREFLIGHT;
}

