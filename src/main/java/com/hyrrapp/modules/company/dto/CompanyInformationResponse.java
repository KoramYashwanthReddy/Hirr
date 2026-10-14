package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyInformationResponse {

    private Long companyId;
    private String legalName;
    private String displayName;
    private String businessRegistrationNumber;
    private String taxId;
    private String companyType;
    private String industry;
    private String companySize;
    private Integer foundedYear;
    private String country;
    private String stateOrRegion;
    private String city;
    private String postalCode;
    private String businessAddress;
    private String contactEmail;
    private String contactPhone;
    private String websiteUrl;
    private String description;
    private String verificationStatus;
    private LocalDateTime updatedAt;
    private Integer profileCompletionPercentage;
    private List<String> missingRequiredFields;
}
