package com.hyrrapp.modules.jobs.authenticity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmployerVerificationSubmissionDto {

    private Long companyId;

    @NotBlank(message = "Company / Employer name is mandatory")
    @Size(max = 255)
    private String companyName;

    @NotBlank(message = "Business registration number / Tax ID is mandatory")
    @Size(max = 100)
    private String businessRegistrationNumber;

    @Size(max = 500)
    private String officialWebsite;

    @NotBlank(message = "Official business email is mandatory")
    @Size(max = 255)
    private String officialEmail;

    @Size(max = 50)
    private String contactPhone;

    @NotBlank(message = "Verification document URL / reference is mandatory")
    @Size(max = 1000)
    private String documentUrl;

    @NotBlank(message = "Document type (e.g. CERTIFICATE_OF_INCORPORATION, TAX_ID, UTILITY_BILL) is mandatory")
    @Size(max = 100)
    private String documentType;
}
