package com.hyrrapp.modules.candidate.dto;

import jakarta.validation.constraints.NotBlank;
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
public class CandidateCertificationDto {

    private Long id;

    @NotBlank(message = "Certification name is required")
    @Size(max = 100, message = "Certification name cannot exceed 100 characters")
    private String name;

    @NotBlank(message = "Issuing organization is required")
    @Size(max = 100, message = "Issuing organization cannot exceed 100 characters")
    private String issuingOrganization;

    private LocalDate issueDate;
    private LocalDate expirationDate;

    @Size(max = 100, message = "Credential ID cannot exceed 100 characters")
    private String credentialId;

    @Size(max = 500, message = "Credential URL cannot exceed 500 characters")
    private String credentialUrl;
}
