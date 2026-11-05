package com.hyrrapp.modules.superadmin.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddIncidentTimelineRequest {
    @NotBlank(message = "Action is mandatory")
    private String action;

    @NotBlank(message = "Note is mandatory")
    private String note;
}

