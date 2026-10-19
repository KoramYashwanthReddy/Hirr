package com.hyrrapp.modules.billing.quota.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountQuotaSummaryDto {

    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private List<QuotaStatusDto> quotas;
}
