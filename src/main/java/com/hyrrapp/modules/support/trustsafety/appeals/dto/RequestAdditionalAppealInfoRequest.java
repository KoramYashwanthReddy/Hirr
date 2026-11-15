package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestAdditionalAppealInfoRequest {

    @NotBlank(message = "Information request description is required")
    private String informationRequested;
}

