package com.hyrrapp.modules.billing.permission.dto;

import com.hyrrapp.modules.billing.permission.BillingPermission;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GrantBillingPermissionRequest {

    @NotNull(message = "Target company member ID is required")
    private Long companyMemberId;

    @NotEmpty(message = "At least one billing permission must be selected")
    private Set<BillingPermission> permissions;

    private LocalDateTime expiresAt;

    private String reason;
}
