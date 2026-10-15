package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DuplicateInvestigationStatus;
import com.hyrrapp.modules.company.entity.DuplicateResolutionAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateResolutionResponse {

    private boolean success;
    private String message;
    private Long investigationId;
    private String investigationNumber;
    private DuplicateInvestigationStatus previousStatus;
    private DuplicateInvestigationStatus newStatus;
    private DuplicateResolutionAction actionTaken;
    private String resolutionNotes;
    private String resolvedByEmail;
    private LocalDateTime resolvedAt;
}
