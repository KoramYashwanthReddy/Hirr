package com.hyrrapp.modules.recruitment.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireEvidenceSubmissionDto {

    private Long id;
    private Long caseId;
    private Long candidateId;
    private Long companyId;
    private Long documentId;
    private String documentName;
    private String documentType;
    private String submissionNotes;
    private LocalDateTime submittedAt;
    private String status;
}

