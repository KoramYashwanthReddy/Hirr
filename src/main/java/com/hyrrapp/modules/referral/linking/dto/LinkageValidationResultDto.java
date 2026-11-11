package com.hyrrapp.modules.referral.linking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.referral.linking.model.LinkageValidationCode;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LinkageValidationResultDto {
    private boolean valid;
    private LinkageValidationCode validationCode;
    private String validationMessage;
    private ReferralApplicationLinkageDto existingLinkage;
    private LinkageConflictDto conflict;
}

