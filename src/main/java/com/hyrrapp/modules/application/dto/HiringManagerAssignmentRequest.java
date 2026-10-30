package com.hyrrapp.modules.application.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HiringManagerAssignmentRequest {

    @NotNull(message = "Hiring manager user ID is required")
    private Long hiringManagerUserId;

    private String notes;
}

