package com.hyrrapp.modules.support.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDraftConfigurationRequest {

    @NotNull(message = "expectedRevision is required for optimistic concurrency check")
    private Integer expectedRevision;

    @NotBlank(message = "payload is required")
    private String payload;

    private String changeDescription;
}

