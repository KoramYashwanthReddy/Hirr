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
public class PublishConfigurationRequest {

    @NotNull(message = "revision is required for publication concurrency check")
    private Integer revision;

    @NotBlank(message = "changeSummary is required")
    private String changeSummary;
}

