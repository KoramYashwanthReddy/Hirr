package com.hyrrapp.modules.billing.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuspendContractRequest {
    @NotBlank(message = "Suspension reason is required")
    private String reason;
}
