package com.hyrrapp.modules.billing.permission.dto;

import com.hyrrapp.modules.billing.permission.BillingPermission;
import lombok.*;

import java.util.List;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EffectiveBillingPermissionsDto {
    private Long companyId;
    private String companyName;
    private Long userId;
    private String userEmail;
    private String memberRole;
    private boolean isCompanyOwner;
    private boolean isPlatformAdmin;
    private Set<BillingPermission> permissions;
    private List<BillingPermissionAssignmentDto> activeDelegatedAssignments;
}
