package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DuplicateResolutionAction;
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
public class DuplicateResolutionRequest {

    @NotNull(message = "Resolution action is required")
    private DuplicateResolutionAction action;

    @NotBlank(message = "Resolution notes are required to document justification")
    @Size(min = 5, max = 2000, message = "Resolution notes must be between 5 and 2000 characters")
    private String notes;

    private Long targetCaseId;
}
