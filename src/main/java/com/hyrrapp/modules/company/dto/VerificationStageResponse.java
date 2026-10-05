package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationStageStatus;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationStageResponse {

    private Long id;
    private VerificationStageType stageType;
    private Integer sequence;
    private VerificationStageStatus status;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private String reviewedByEmail;
    private String reviewNotes;
}
