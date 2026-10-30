package com.hyrrapp.modules.recruitment.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireEvidenceSubmissionRequest {

    private Long documentId;
    private String documentName;
    private String documentType;
    private String candidateNotes;
}

