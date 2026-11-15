package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddReportNoteRequest {

    @NotBlank(message = "Note text is required")
    private String noteText;

    @Builder.Default
    private Boolean isConfidential = true;
}

