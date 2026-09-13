package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyChangeRequestResponse {
    private Long id;
    private Long companyId;
    private String ticketNumber;
    private String section;
    private String targetField;
    private String currentValue;
    private String requestedValue;
    private String reason;
    private String proofFileName;
    private boolean hasProofFile;
    private String status; // PENDING_REVIEW, UNDER_AUDIT, APPROVED, REJECTED
    private String submittedAtFormatted;
    private String adminNotes;
}
