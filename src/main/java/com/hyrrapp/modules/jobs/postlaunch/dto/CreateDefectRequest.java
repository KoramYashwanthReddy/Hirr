package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.DefectCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectPriority;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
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
public class CreateDefectRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title cannot exceed 200 characters")
    private String title;

    @NotBlank(message = "Description is required")
    @Size(max = 4000, message = "Description cannot exceed 4000 characters")
    private String description;

    @NotNull(message = "Category is required")
    private DefectCategory category;

    @NotNull(message = "Severity is required")
    private DefectSeverity severity;

    @NotNull(message = "Priority is required")
    private DefectPriority priority;

    @NotBlank(message = "Affected module is required")
    @Size(max = 100, message = "Affected module cannot exceed 100 characters")
    private String affectedModule;

    @Size(max = 50, message = "Environment cannot exceed 50 characters")
    private String environment;

    @Size(max = 2000, message = "Reproduction steps cannot exceed 2000 characters")
    private String reproductionSteps;

    @Size(max = 1000, message = "Expected behavior cannot exceed 1000 characters")
    private String expectedBehavior;

    @Size(max = 1000, message = "Actual behavior cannot exceed 1000 characters")
    private String actualBehavior;

    @Size(max = 500, message = "Evidence reference cannot exceed 500 characters")
    private String evidenceReference;

    @Size(max = 150, message = "Assigned to cannot exceed 150 characters")
    private String assignedTo;
}

