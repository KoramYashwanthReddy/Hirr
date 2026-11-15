package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OverrideConflictRequest {

    @NotBlank(message = "Conflict override reason is required")
    private String conflictOverrideReason;
}

