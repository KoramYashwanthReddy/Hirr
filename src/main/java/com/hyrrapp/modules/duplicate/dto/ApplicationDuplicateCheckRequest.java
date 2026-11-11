package com.hyrrapp.modules.duplicate.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationDuplicateCheckRequest {

    @NotNull(message = "Candidate ID cannot be null")
    private Long candidateId;

    @NotNull(message = "Job ID cannot be null")
    private Long jobId;

    private Long companyId;
    private Long resumeDocumentId;
    private String correlationId;
}

