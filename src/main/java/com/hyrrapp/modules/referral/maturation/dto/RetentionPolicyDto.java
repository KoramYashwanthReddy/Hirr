package com.hyrrapp.modules.referral.maturation.dto;

import com.hyrrapp.modules.referral.maturation.enums.DeadlineConvention;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetentionPolicyDto {

    private Long id;
    private String policyCode;
    private String policyName;
    private Long companyId;
    private Long campaignId;
    private Integer retentionDays;
    private Integer versionNumber;
    private RetentionPolicyStatus status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private Boolean requiresJoiningConfirmation;
    private Boolean disqualifyOnEarlyTermination;
    private DeadlineConvention deadlineConvention;
    private String timeZone;
    private String description;
    private LocalDateTime createdAt;
}

