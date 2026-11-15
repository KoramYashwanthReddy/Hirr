package com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionConfirmationRequest {
    @NotBlank(message = "Outcome is required")
    @Pattern(regexp = "CONFIRMED_RESOLVED|NOT_RESOLVED", message = "Outcome must be either CONFIRMED_RESOLVED or NOT_RESOLVED")
    private String outcome;

    private String explanation;
    private String idempotencyKey;
}

