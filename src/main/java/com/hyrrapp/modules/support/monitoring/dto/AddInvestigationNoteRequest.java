package com.hyrrapp.modules.support.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddInvestigationNoteRequest {

    @NotBlank(message = "content is required")
    private String content;

    private String noteType; // NOTE, DIAGNOSTIC_FINDING, ROOT_CAUSE, MITIGATION
}

