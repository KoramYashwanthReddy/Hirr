package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReopenInvestigationRequest {

    @NotBlank(message = "Reopening reason is required")
    private String reopeningReason;
}

