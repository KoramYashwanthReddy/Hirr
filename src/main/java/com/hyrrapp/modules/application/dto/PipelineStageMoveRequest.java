package com.hyrrapp.modules.application.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PipelineStageMoveRequest {

    @JsonAlias({"candidateId", "applicationId"})
    private Long applicationId;

    @NotBlank(message = "Destination stage is required")
    @JsonAlias({"stage", "toStage", "status"})
    private String toStage;

    private String reason;
    private String notes;
    private Long expectedVersion;
}
