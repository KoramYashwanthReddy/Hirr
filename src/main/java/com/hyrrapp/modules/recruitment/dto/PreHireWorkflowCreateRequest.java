package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireWorkflowCreateRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    private LocalDate targetStartDate;

    private String notes;

    private List<Long> customRequirementTemplateIds;
}

