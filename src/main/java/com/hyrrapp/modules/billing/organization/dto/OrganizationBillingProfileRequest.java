package com.hyrrapp.modules.billing.organization.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationBillingProfileRequest {

    @NotBlank(message = "Legal company name is required")
    @Size(max = 200, message = "Legal company name cannot exceed 200 characters")
    private String legalCompanyName;

    @Size(max = 50, message = "Tax ID cannot exceed 50 characters")
    private String taxId;

    @Size(max = 50, message = "Tax ID type cannot exceed 50 characters")
    private String taxIdType;

    @NotBlank(message = "Billing contact name is required")
    @Size(max = 150, message = "Billing contact name cannot exceed 150 characters")
    private String billingContactName;

    @NotBlank(message = "Billing contact email is required")
    @Email(message = "Billing contact email must be valid")
    @Size(max = 150, message = "Billing contact email cannot exceed 150 characters")
    private String billingContactEmail;

    @Size(max = 30, message = "Billing contact phone cannot exceed 30 characters")
    private String billingContactPhone;

    @NotBlank(message = "Billing address line 1 is required")
    @Size(max = 255, message = "Billing address line 1 cannot exceed 255 characters")
    private String billingAddressLine1;

    @Size(max = 255, message = "Billing address line 2 cannot exceed 255 characters")
    private String billingAddressLine2;

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City cannot exceed 100 characters")
    private String city;

    @Size(max = 100, message = "State or province cannot exceed 100 characters")
    private String stateOrProvince;

    @NotBlank(message = "Postal code is required")
    @Size(max = 20, message = "Postal code cannot exceed 20 characters")
    private String postalCode;

    @NotBlank(message = "Country code is required")
    @Size(min = 2, max = 10, message = "Country code must be 2-10 characters")
    private String countryCode;

    @Size(min = 3, max = 10, message = "Currency must be 3-10 characters")
    private String currency;

    @Size(max = 1000, message = "Notes cannot exceed 1000 characters")
    private String notes;
}
