package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalateCaseRequest {
    private String priority; // HIGH, URGENT, CRITICAL

    @NotBlank(message = "Reason is required for escalating a case")
    private String reason;

    private Long assignToUserId;
    private String internalNote;
}
