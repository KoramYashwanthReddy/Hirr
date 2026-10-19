package com.hyrrapp.modules.billing.dto.tax;

import com.hyrrapp.modules.billing.entity.TaxCustomerClassification;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxProfileRequestDto {

    @NotBlank(message = "Legal name is required")
    @Size(max = 200, message = "Legal name must not exceed 200 characters")
    private String legalName;

    @NotBlank(message = "Country code is required")
    @Pattern(regexp = "^[A-Z]{2}$", message = "Country code must be a 2-letter ISO code")
    private String countryCode;

    @Size(max = 20, message = "State/region code must not exceed 20 characters")
    private String stateRegionCode;

    @Size(max = 100, message = "City must not exceed 100 characters")
    private String city;

    @Size(max = 30, message = "Postal code must not exceed 30 characters")
    private String postalCode;

    @Size(max = 300, message = "Address line 1 must not exceed 300 characters")
    private String addressLine1;

    @Size(max = 300, message = "Address line 2 must not exceed 300 characters")
    private String addressLine2;

    @Size(max = 100, message = "Tax ID must not exceed 100 characters")
    private String taxId;

    @Size(max = 50, message = "Tax ID type must not exceed 50 characters")
    private String taxIdType;

    private TaxCustomerClassification customerClassification;

    @Size(max = 100, message = "Exemption certificate number must not exceed 100 characters")
    private String exemptionCertificateNumber;

    @Size(max = 300, message = "Exemption reason must not exceed 300 characters")
    private String exemptionReason;
}
