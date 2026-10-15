package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationEscalationLevel;
import com.hyrrapp.modules.company.entity.VerificationSlaStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CaseSlaDetailResponse {
    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private String priority;
    private String currentStage;
    private String caseStatus;

    private String policyKey;
    private String policyName;
    private int targetDurationHours;
    private String durationType;

    private LocalDateTime slaStartTime;
    private LocalDateTime slaDeadline;
    private VerificationSlaStatus slaStatus;
    private VerificationEscalationLevel escalationLevel;

    private long elapsedMinutes;
    private long remainingMinutes;
    private boolean overdue;
    private long overdueMinutes;

    private boolean reminderSent;
    private LocalDateTime reminderSentAt;
    private boolean escalated;
    private LocalDateTime escalatedAt;
    private boolean paused;
    private LocalDateTime pausedAt;
    private long totalPausedMinutes;
    private LocalDateTime actualCompletedAt;

    private String assignedReviewerEmail;
    private String assignedReviewerName;
}
