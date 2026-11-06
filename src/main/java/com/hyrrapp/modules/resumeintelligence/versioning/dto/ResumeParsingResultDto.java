package com.hyrrapp.modules.resumeintelligence.versioning.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeParsingResultDto {

    private Long id;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private Integer versionNumber;
    private String parserVersion;
    private String schemaVersion;
    private String status;
    private String structuredPayload;
    private List<String> sectionsDetected;
    private BigDecimal confidenceScore;
    private String failureReason;
    private LocalDateTime parsedAt;
    private LocalDateTime createdAt;
}

