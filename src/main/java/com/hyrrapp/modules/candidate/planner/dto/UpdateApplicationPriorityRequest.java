package com.hyrrapp.modules.candidate.planner.dto;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateApplicationPriorityRequest {

    @NotNull(message = "Priority level is required")
    private ApplicationPriorityLevel priority;

    @Size(max = 2000, message = "Private notes cannot exceed 2000 characters")
    private String notes;
}

