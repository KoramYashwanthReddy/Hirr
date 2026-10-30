package com.hyrrapp.modules.recruitment.compensation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedComparisonRequest {

    @NotBlank(message = "Comparison title is required")
    @Size(max = 255, message = "Comparison title must not exceed 255 characters")
    private String title;

    @Size(max = 2000, message = "Notes must not exceed 2000 characters")
    private String notes;

    @NotEmpty(message = "At least one compensation item reference is required")
    @Valid
    @Builder.Default
    private List<ComparisonItemReference> items = new ArrayList<>();
}

