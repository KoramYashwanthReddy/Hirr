package com.hyrrapp.modules.fraudqueue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseAlertDto {
    private Long id;
    private Long caseId;
    private String alertReference;
    private String sourceModule;
    private String alertType;
    private String severity;
    private String title;
    private String description;
    private String evidencePayloadJson;
    private String signalSourceRef;
    private LocalDateTime createdAt;
}

