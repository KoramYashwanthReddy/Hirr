package com.hyrrapp.modules.application.transparency.dto;

import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateResponseCommitmentRequest {

    @NotNull(message = "Commitment type is required")
    private CommitmentType commitmentType;

    @NotNull(message = "Expected response date is required")
    private LocalDateTime expectedResponseDate;

    @NotBlank(message = "Candidate explanation is required")
    private String candidateExplanation;
}

