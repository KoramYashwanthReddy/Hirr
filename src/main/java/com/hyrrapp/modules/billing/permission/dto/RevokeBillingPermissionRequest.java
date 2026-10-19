package com.hyrrapp.modules.billing.permission.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevokeBillingPermissionRequest {
    private String reason;
}
