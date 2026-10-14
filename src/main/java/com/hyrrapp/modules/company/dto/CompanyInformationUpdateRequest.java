package com.hyrrapp.modules.company.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.hyrrapp.common.exception.BadRequestException;
import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyInformationUpdateRequest {

    @NotBlank(message = "Legal company name is required")
    @Size(min = 2, max = 255, message = "Legal company name must be between 2 and 255 characters")
    private String legalName;

    @Size(max = 255, message = "Display name cannot exceed 255 characters")
    private String displayName;

    @NotBlank(message = "Business registration number is required")
    @Size(min = 2, max = 100, message = "Business registration number must be between 2 and 100 characters")
    private String businessRegistrationNumber;

    @Size(max = 100, message = "Tax ID cannot exceed 100 characters")
    private String taxId;

    @NotBlank(message = "Company type is required")
    @Size(max = 100, message = "Company type cannot exceed 100 characters")
    private String companyType;

    @Size(max = 255, message = "Industry cannot exceed 255 characters")
    private String industry;

    @Size(max = 100, message = "Company size cannot exceed 100 characters")
    private String companySize;

    @Min(value = 1800, message = "Established year must be 1800 or later")
    @Max(value = 9999, message = "Established year is invalid")
    private Integer foundedYear;

    @NotBlank(message = "Country is required")
    @Size(min = 2, max = 100, message = "Country must be between 2 and 100 characters")
    private String country;

    @Size(max = 100, message = "State or region cannot exceed 100 characters")
    private String stateOrRegion;

    @Size(max = 100, message = "City cannot exceed 100 characters")
    private String city;

    @Size(max = 30, message = "Postal code cannot exceed 30 characters")
    private String postalCode;

    @Size(max = 500, message = "Business address cannot exceed 500 characters")
    private String businessAddress;

    @NotBlank(message = "Business contact email is required")
    @Email(message = "A valid business contact email address is required")
    @Size(max = 255, message = "Contact email cannot exceed 255 characters")
    private String contactEmail;

    @Size(max = 30, message = "Contact phone cannot exceed 30 characters")
    @Pattern(regexp = "^$|^\\+?[0-9 ()-]{7,30}$", message = "Contact phone must contain a valid phone number")
    private String contactPhone;

    @Pattern(regexp = "^(https?://).*", message = "Website URL must start with http:// or https://")
    @Size(max = 255, message = "Website URL cannot exceed 255 characters")
    private String websiteUrl;

    @Size(max = 2000, message = "Company description cannot exceed 2000 characters")
    private String description;

    @JsonAnySetter
    public void rejectUnexpectedProperty(String fieldName, Object value) {
        throw new BadRequestException("Unsupported company information field: " + fieldName);
    }
}
