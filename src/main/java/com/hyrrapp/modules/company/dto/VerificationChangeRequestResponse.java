package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationStageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationChangeRequestResponse {
    private Long id;
    private Long verificationCaseId;
    private Long caseId;
    private VerificationStageType stageType;
    private VerificationStageType targetStage;
    private Long documentId;
    private String documentName;
    private String category;
    private String reason;
    private String requiredAction;
    private List<String> requestedFields;
    private String status;
    private String requestedByName;
    private String requestedByEmail;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private String createdAtFormatted;
}
