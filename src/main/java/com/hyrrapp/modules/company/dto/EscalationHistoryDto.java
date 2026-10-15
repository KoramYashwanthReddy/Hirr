package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationEscalationLevel;
import com.hyrrapp.modules.company.entity.VerificationEscalationTriggerType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscalationHistoryDto {
    private Long id;
    private Long caseId;
    private String caseNumber;
    private VerificationEscalationLevel escalationLevel;
    private VerificationEscalationTriggerType triggerType;
    private String actorEmail;
    private Long actorUserId;
    private String reason;
    private String previousReviewerEmail;
    private String newReviewerEmail;
    private String actionTaken;
    private LocalDateTime createdAt;
}
