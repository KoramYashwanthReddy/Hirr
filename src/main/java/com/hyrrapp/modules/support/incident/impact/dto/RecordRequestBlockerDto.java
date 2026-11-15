package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordRequestBlockerDto {

    @NotBlank(message = "Blocker reason is required")
    private String blockerReason;
}

