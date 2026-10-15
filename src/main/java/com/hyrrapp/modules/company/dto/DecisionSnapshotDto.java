package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionSnapshotDto {

    private Long decisionEventId;
    private Long caseId;
    private String caseNumber;
    private String companyName;
    private String decisionType;
    private String stage;
    private String decisionActor;
    private String decisionReason;
    private String outcome;
    private LocalDateTime timestamp;

    @Builder.Default
    private List<EvidenceDocumentSnapshotDto> activeEvidenceDocuments = new ArrayList<>();

    @Builder.Default
    private Map<String, String> stageStatuses = new HashMap<>();

    private String policyVersion;
}
