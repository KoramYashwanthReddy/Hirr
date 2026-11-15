package com.hyrrapp.common.supplychain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateExceptionRequest {

    @NotBlank(message = "vulnerabilityId must not be blank")
    private String vulnerabilityId;

    @NotBlank(message = "reason must not be blank")
    private String reason;

    @NotBlank(message = "riskAssessment must not be blank")
    private String riskAssessment;

    private String mitigationDetails;

    @NotNull(message = "durationDays must not be null")
    @Builder.Default
    private Integer durationDays = 60;
}

