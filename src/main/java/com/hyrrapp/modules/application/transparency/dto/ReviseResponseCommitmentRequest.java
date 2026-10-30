package com.hyrrapp.modules.application.transparency.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviseResponseCommitmentRequest {

    @NotNull(message = "New expected response date is required")
    private LocalDateTime newExpectedResponseDate;

    @NotBlank(message = "Revision reason is required")
    private String revisionReason;

    private String candidateExplanation;
}

