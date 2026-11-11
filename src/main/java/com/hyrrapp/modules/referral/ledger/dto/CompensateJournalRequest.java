package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensateJournalRequest {

    @NotBlank(message = "Compensation reason is mandatory")
    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}

