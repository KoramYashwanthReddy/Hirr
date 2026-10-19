package com.hyrrapp.modules.billing.risk.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscalateCaseRequest {

    @NotBlank(message = "reason is required")
    private String reason;

    private String notes;
}
