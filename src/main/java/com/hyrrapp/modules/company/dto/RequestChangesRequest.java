package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationStageType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestChangesRequest {

    @NotNull(message = "Stage type is required")
    private VerificationStageType stageType;

    private String category;
    private List<String> requestedFields;

    @NotBlank(message = "Reason for requesting changes is required")
    private String reason;

    private String notes;

    public VerificationStageType getTargetStage() {
        return stageType;
    }
}
