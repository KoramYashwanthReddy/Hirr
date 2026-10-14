package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyProfileRequest {

    @NotBlank(message = "Legal company name is required")
    @Size(max = 255, message = "Legal company name must not exceed 255 characters")
    private String legalName;

    @NotBlank(message = "Display company name is required")
    @Size(max = 255, message = "Display company name must not exceed 255 characters")
    private String displayName;

    @NotNull(message = "Company type is required")
    private CompanyType companyType;

    @NotBlank(message = "Industry is required")
    @Size(max = 255, message = "Industry must not exceed 255 characters")
    private String industry;

    @NotBlank(message = "Company website is required")
    @Size(max = 255, message = "Website URL must not exceed 255 characters")
    @Pattern(regexp = "https?://[^\\s]+", message = "Website must be a valid HTTP or HTTPS URL")
    private String website;

    @NotBlank(message = "Country is required")
    @Size(max = 255, message = "Country must not exceed 255 characters")
    private String country;

    @NotBlank(message = "State / Province is required")
    @Size(max = 255, message = "State must not exceed 255 characters")
    private String state;

    @NotBlank(message = "City is required")
    @Size(max = 255, message = "City must not exceed 255 characters")
    private String city;

    @NotBlank(message = "Postal code is required")
    @Size(max = 50, message = "Postal code must not exceed 50 characters")
    private String postalCode;

    @Size(max = 100, message = "Registration number must not exceed 100 characters")
    private String registrationNumber;

    @Size(max = 100, message = "Tax identifier must not exceed 100 characters")
    private String taxId;

    @Size(max = 100, message = "GST number must not exceed 100 characters")
    private String gstNumber;

    @Size(max = 100, message = "VAT number must not exceed 100 characters")
    private String vatNumber;

    @Size(max = 100, message = "EIN number must not exceed 100 characters")
    private String einNumber;

    @Size(max = 2000, message = "Company description must not exceed 2000 characters")
    private String description;
}
