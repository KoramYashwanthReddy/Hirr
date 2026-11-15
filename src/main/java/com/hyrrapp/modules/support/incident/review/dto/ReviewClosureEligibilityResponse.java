package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewClosureEligibilityResponse {

    private Long reviewId;
    private String reviewReference;
    private Boolean eligible;
    private Boolean reportApproved;
    private Long totalActionCount;
    private Long mandatoryActionCount;
    private Long unverifiedMandatoryActionCount;
    private List<String> blockingReasons;
    private Boolean canOverrideWithManagerPermission;
}

