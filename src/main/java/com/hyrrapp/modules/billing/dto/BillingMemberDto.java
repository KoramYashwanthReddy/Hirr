package com.hyrrapp.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingMemberDto {
    private Long userId;
    private String fullName;
    private String email;
    private String role;
    private String status;
    private boolean canManageBilling;
    private boolean canViewInvoices;
}
