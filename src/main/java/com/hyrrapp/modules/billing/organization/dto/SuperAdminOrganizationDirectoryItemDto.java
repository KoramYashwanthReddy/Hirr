package com.hyrrapp.modules.billing.organization.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuperAdminOrganizationDirectoryItemDto {
    private Long companyId;
    private String companyName;
    private String domain;
    private Long billingAccountId;
    private String accountNumber;
    private String accountStatus;
    private String subscriptionStatus;
    private String planName;
    private Integer membersCount;
    private Long inconsistenciesCount;
    private LocalDateTime createdAt;
}
