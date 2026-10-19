package com.hyrrapp.modules.billing.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TerminateContractRequest {
    @NotBlank(message = "Termination reason is required")
    private String reason;
}
