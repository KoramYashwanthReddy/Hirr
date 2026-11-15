package com.hyrrapp.modules.support.requirements.dto;

import com.hyrrapp.modules.support.requirements.entity.RequirementStatus;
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
public class UpdateRequirementStatusRequest {

    @NotNull(message = "New status is required")
    private RequirementStatus status;

    @Size(max = 1000, message = "Reason must not exceed 1000 characters")
    private String reason;
}

