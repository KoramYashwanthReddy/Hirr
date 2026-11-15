package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosticErrorObservationDto {
    private String errorId;
    private String caseId;
    private String category;
    private Integer httpStatus;
    private String httpMethod;
    private String endpointTemplate;
    private String correlationId;
    private String serviceComponent;
    private String errorSummary;
    private String sanitizedDetails;
    private String environment;
    private String severity;
    private String status;
    private Integer occurrenceCount;
    private LocalDateTime firstSeenAt;
    private LocalDateTime lastSeenAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

