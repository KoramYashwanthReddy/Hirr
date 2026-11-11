package com.hyrrapp.modules.referral.maturation.dto;

import com.hyrrapp.modules.referral.maturation.enums.MaturationRecordStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardMaturationEvaluationResultDto {

    private Long payableId;
    private Long allocationId;
    private Long companyId;
    private Long campaignId;
    private Long referralSubmissionId;
    private Long beneficiaryUserId;
    private boolean matured;
    private String maturationReference;
    private LocalDate retentionStartDate;
    private Integer retentionDays;
    private LocalDateTime maturationDeadline;
    private BigDecimal maturedAmount;
    private String currency;
    private MaturationRecordStatus status;
    private String failureReason;
    private String creditAwardReference;
    private String creditTransactionReference;
    private BigDecimal creditMaturedQuantity;
    private String creditLifecycleState;
}

