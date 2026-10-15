package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDuplicateCheckRequest {

    @Size(max = 255, message = "Company name must not exceed 255 characters")
    private String companyName;

    @Size(max = 255, message = "Domain must not exceed 255 characters")
    private String domain;

    @Size(max = 255, message = "Website must not exceed 255 characters")
    private String website;

    @Size(max = 100, message = "Registration number must not exceed 100 characters")
    private String registrationNumber;

    @Size(max = 100, message = "Tax ID must not exceed 100 characters")
    private String taxId;

    @Size(max = 100, message = "Country must not exceed 100 characters")
    private String country;

    @Size(max = 255, message = "Address must not exceed 255 characters")
    private String address;

    private Long excludeCompanyId;

    private List<String> documentChecksums;
}
