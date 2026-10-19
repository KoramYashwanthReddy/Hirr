package com.hyrrapp.modules.billing.permission.dto;

import com.hyrrapp.modules.billing.permission.BillingPermission;
import lombok.*;

import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuperAdminBillingDelegateDto {
    private Long companyId;
    private String companyName;
    private Long userId;
    private String userEmail;
    private String memberRole;
    private Set<BillingPermission> permissions;
    private int totalActivePermissions;
    private boolean hasHighRiskPermissions;
}
