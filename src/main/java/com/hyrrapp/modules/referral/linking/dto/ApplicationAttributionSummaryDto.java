package com.hyrrapp.modules.referral.linking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.referral.linking.model.LinkageAttributionSource;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationAttributionSummaryDto {
    private Long applicationId;
    private boolean hasReferral;
    @JsonProperty("isAuthoritative")
    private boolean isAuthoritative;
    private ReferralApplicationLinkageDto linkage;
    private LinkageAttributionSource attributionSource;
    private String conflictSummary;
    private boolean hasPendingConflict;
    private boolean canResolveConflict;
}

