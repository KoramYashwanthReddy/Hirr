package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRoundRequest {

    @NotBlank(message = "Round name is required")
    @Size(max = 100, message = "Round name cannot exceed 100 characters")
    private String roundName;

    @NotNull(message = "Round type is required")
    private InterviewRoundType roundType;

    @NotNull(message = "Sequence order is required")
    @Min(value = 1, message = "Sequence order must be greater than or equal to 1")
    private Integer sequenceOrder;

    @NotNull(message = "Expected duration is required")
    @Min(value = 15, message = "Duration must be at least 15 minutes")
    private Integer expectedDurationMinutes;

    @Builder.Default
    private Boolean isRequired = true;

    @Size(max = 1000, message = "Objective cannot exceed 1000 characters")
    private String objective;

    @Size(max = 100, message = "Evaluation template key cannot exceed 100 characters")
    private String evaluationTemplateKey;
}

