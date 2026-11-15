package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterEvidenceRequest {

    @NotBlank(message = "Evidence type is required")
    private String evidenceType; // COMMUNICATION_RECORD, USER_PROFILE_SNAPSHOT, JOB_POSTING_SNAPSHOT, REPORT_ATTACHMENT, INVESTIGATOR_OBSERVATION, SYSTEM_AUDIT_LOG, AUTHORIZED_DOCUMENT, OTHER

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotBlank(message = "Source type is required")
    private String sourceType; // USER_SUBMITTED, PLATFORM_RECORD, INVESTIGATOR_OBSERVATION, IMPORTED_RECORD, EXTERNAL_SOURCE

    private String sourceReference;
    private Long sourceRecordId;

    @Builder.Default
    private String sensitivityLevel = "STANDARD_INTERNAL"; // STANDARD_INTERNAL, CONFIDENTIAL, HIGHLY_RESTRICTED

    private String originalFilename;
    private String mediaType;
    private String contentBase64;
    private String precomputedDigest;
}

