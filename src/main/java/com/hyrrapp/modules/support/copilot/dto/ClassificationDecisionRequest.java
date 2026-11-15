package com.hyrrapp.modules.support.copilot.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassificationDecisionRequest {
    @NotBlank(message = "Decision is required (ACCEPTED, EDITED, REJECTED)")
    private String decision;
    private String editedCategory;
    private String editedQueue;
    private String editedPriority;
    private String notes;
}

