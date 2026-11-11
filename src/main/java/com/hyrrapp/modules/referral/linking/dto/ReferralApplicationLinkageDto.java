package com.hyrrapp.modules.referral.linking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.referral.linking.model.LinkageAttributionSource;
import com.hyrrapp.modules.referral.linking.model.LinkageStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralApplicationLinkageDto {
    private Long id;
    private String linkageReference;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private Long companyId;
    private Long jobId;
    private Long candidateUserId;
    private Long referrerUserId;
    private Long campaignId;
    private Long attributionId;
    private Long resumeDocumentId;
    private Long resumeCompletenessValidationId;
    private LinkageStatus linkageStatus;
    private LinkageAttributionSource attributionSource;
    private LocalDateTime attributionTimestamp;
    @JsonProperty("isAuthoritative")
    private Boolean isAuthoritative;
    private String metadata;
    private String candidateName;
    private String candidateEmail;
    private String referrerName;
    private String jobTitle;
    private String companyName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

