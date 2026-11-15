package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CloseReportRequest {

    @NotBlank(message = "Closure reason is required")
    private String closureReason;

    private String safeClosureSummary;
}

