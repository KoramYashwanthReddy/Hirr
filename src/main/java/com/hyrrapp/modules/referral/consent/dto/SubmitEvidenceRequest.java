package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.model.EvidenceCategory;
import com.hyrrapp.modules.referral.consent.model.EvidenceSource;
import com.hyrrapp.modules.referral.consent.model.RetentionClassification;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitEvidenceRequest {

    @NotNull(message = "jobApplicationId is required")
    private Long jobApplicationId;

    private Long referralSubmissionId;

    private Long verificationRecordId;

    private String verificationRecordType;

    @NotNull(message = "evidenceCategory is required")
    private EvidenceCategory evidenceCategory;

    @NotBlank(message = "documentReference is required")
    @Size(max = 500)
    private String documentReference;

    @NotBlank(message = "fileName is required")
    @Size(max = 255)
    private String fileName;

    @NotBlank(message = "contentType is required")
    @Size(max = 128)
    private String contentType;

    @NotNull(message = "fileSizeBytes is required")
    private Long fileSizeBytes;

    @Size(max = 64)
    private String fileChecksumSha256;

    @Builder.Default
    private EvidenceSource evidenceSource = EvidenceSource.CANDIDATE_SUBMISSION;

    @Builder.Default
    private RetentionClassification retentionClassification = RetentionClassification.STANDARD_RECRUITMENT;

    @Size(max = 128)
    private String idempotencyKey;
}

