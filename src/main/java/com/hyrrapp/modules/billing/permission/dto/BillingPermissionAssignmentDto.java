package com.hyrrapp.modules.billing.permission.dto;

import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingPermissionAssignmentDto {
    private Long id;
    private Long companyId;
    private Long companyMemberId;
    private Long userId;
    private String memberName;
    private String memberEmail;
    private String memberRole;
    private BillingPermission permission;
    private String category;
    private String description;
    private boolean highRisk;
    private BillingPermissionAssignmentStatus status;
    private String grantedByEmail;
    private LocalDateTime expiresAt;
    private boolean isExpired;
    private String reason;
    private LocalDateTime createdAt;
    private LocalDateTime revokedAt;
    private String revocationReason;
}
