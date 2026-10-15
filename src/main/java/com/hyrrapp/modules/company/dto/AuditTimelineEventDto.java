package com.hyrrapp.modules.company.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditTimelineEventDto {

    private Long id;
    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private String eventCategory;
    private String action;
    private String stage;
    private String actorEmail;
    private Long actorId;
    private String actorType;
    private String previousStatus;
    private String newStatus;
    private String outcome;
    private String reason;
    private String details;
    private String fieldName;
    private String previousValue;
    private String newValue;
    private Long documentId;
    private Integer documentVersion;
    private String documentChecksum;
    private String evidenceSnapshot;

    @JsonProperty("isCompanyFacing")
    private Boolean isCompanyFacing;

    private String correlationId;
    private LocalDateTime createdAt;
}
