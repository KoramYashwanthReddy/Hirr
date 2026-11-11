package com.hyrrapp.modules.referral.hiring.dto;

import com.hyrrapp.modules.referral.hiring.model.ConfirmationSource;
import com.hyrrapp.modules.referral.hiring.model.JoiningConfirmationStatus;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JoiningConfirmationDto {
    private Long id;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private Long hiringVerificationId;
    private Long candidateUserId;
    private Long companyId;
    private Long jobId;
    private LocalDate actualJoiningDate;
    private ConfirmationSource confirmationSource;
    private JoiningConfirmationStatus status;
    private LocalDateTime confirmedAt;
    private Long confirmedByUserId;
    private String confirmationNotes;
    private String evidenceReference;
    private LocalDateTime revokedAt;
    private Long revokedByUserId;
    private String revocationReason;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

