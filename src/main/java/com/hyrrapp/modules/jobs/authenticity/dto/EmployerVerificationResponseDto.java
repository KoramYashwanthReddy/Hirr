package com.hyrrapp.modules.jobs.authenticity.dto;

import com.hyrrapp.modules.jobs.authenticity.enums.EmployerVerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmployerVerificationResponseDto {
    private Long id;
    private Long companyId;
    private Long userId;
    private String companyName;
    private String businessRegistrationNumber;
    private String officialWebsite;
    private String officialEmail;
    private String contactPhone;
    private String documentUrl;
    private String documentType;
    private EmployerVerificationStatus status;
    private String reviewedBy;
    private String reviewNotes;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
