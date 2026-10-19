package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.domain.model.TrialEligibilityReason;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrialEligibilityDto {
    private boolean eligible;
    private TrialEligibilityReason reason;
    private String message;
    private Integer trialPeriodDays;
    private LocalDateTime expectedTrialStartDate;
    private LocalDateTime expectedTrialEndDate;
    private Long planId;
    private String planName;
    private String audience;
}
