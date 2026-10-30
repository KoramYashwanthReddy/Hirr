package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import jakarta.validation.constraints.NotEmpty;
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
public class AtsBulkStatusTransitionRequest {

    @NotEmpty(message = "At least one application ID must be provided")
    private List<Long> applicationIds;

    @NotNull(message = "Target status is required")
    private ApplicationStatus targetStatus;

    private String reason;
    private String notes;
}

