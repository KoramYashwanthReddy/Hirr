package com.hyrrapp.modules.referral.hiring.dto;

import com.hyrrapp.modules.referral.hiring.model.ConfirmationSource;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmJoiningRequest {

    private Long hiringVerificationId;

    @NotNull(message = "actualJoiningDate is required")
    private LocalDate actualJoiningDate;

    private ConfirmationSource confirmationSource;

    @Size(max = 512)
    private String evidenceReference;

    @Size(max = 2000)
    private String confirmationNotes;

    @Size(max = 128)
    private String idempotencyKey;
}

