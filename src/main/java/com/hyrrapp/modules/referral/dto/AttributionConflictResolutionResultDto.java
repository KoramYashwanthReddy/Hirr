package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ConflictResolutionDecision;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttributionConflictResolutionResultDto {

    private Long conflictId;
    private Long attributionId;
    private ConflictStatus status;
    private ConflictResolutionDecision decision;
    private String reasonCode;
    private String message;
    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
}

