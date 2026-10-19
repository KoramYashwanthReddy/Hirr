package com.hyrrapp.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBillingContactRequest {
    private String billingName;
    private String billingEmail;
    private String billingPhone;
    private String billingAddress;
    private String taxId;
}
