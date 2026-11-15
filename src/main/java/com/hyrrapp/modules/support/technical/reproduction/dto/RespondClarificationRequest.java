package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RespondClarificationRequest {

    @NotBlank(message = "response is required")
    private String response;

    private String attachedEvidenceId;
}

