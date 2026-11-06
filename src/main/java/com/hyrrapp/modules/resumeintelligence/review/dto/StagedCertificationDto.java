package com.hyrrapp.modules.resumeintelligence.review.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedCertificationDto {
    private Long id;

    @Size(max = 120, message = "Certification name cannot exceed 120 characters")
    private String name;

    @Size(max = 120, message = "Issuing organization cannot exceed 120 characters")
    private String issuingOrganization;

    private LocalDate issueDate;
    private LocalDate expirationDate;

    @Size(max = 100, message = "Credential ID cannot exceed 100 characters")
    private String credentialId;

    @Size(max = 500, message = "Credential URL cannot exceed 500 characters")
    private String credentialUrl;
}

