package com.hyrrapp.modules.billing.organization.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationBillingProfileDto {
    private Long id;
    private Long companyId;
    private String companyName;
    private Long billingAccountId;
    private String accountNumber;
    private String legalCompanyName;
    private String taxId;
    private String taxIdType;
    private String billingContactName;
    private String billingContactEmail;
    private String billingContactPhone;
    private String billingAddressLine1;
    private String billingAddressLine2;
    private String city;
    private String stateOrProvince;
    private String postalCode;
    private String countryCode;
    private String currency;
    private String notes;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
