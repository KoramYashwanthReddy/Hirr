package com.hyrrapp.profile.dto;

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
public class CertificationDto {
    private Long id;

    @NotBlank(message = "Certification name is required")
    @Size(max = 150, message = "Name must not exceed 150 characters")
    private String name;

    @NotBlank(message = "Issuing organization is required")
    @Size(max = 150, message = "Issuing organization must not exceed 150 characters")
    private String issuingOrganization;

    @Size(max = 20, message = "Issue month must not exceed 20 characters")
    private String issueMonth;

    private Integer issueYear;

    @Size(max = 20, message = "Expiration month must not exceed 20 characters")
    private String expirationMonth;

    private Integer expirationYear;

    @Size(max = 100, message = "Credential ID must not exceed 100 characters")
    private String credentialId;

    @Size(max = 255, message = "Credential URL must not exceed 255 characters")
    private String credentialUrl;
}
