package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignBillingCaseRequest {

    @NotBlank(message = "Specialist ID is required")
    private String specialistId;

    @NotBlank(message = "Specialist Name is required")
    private String specialistName;

    private String teamId;

    private String teamName;
}

