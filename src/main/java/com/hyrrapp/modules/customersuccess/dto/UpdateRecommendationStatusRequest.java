package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRecommendationStatusRequest {

    @NotBlank(message = "status is required")
    private String status; // OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, DISMISSED

    private Long assignedOwnerId;

    private String assignedOwnerName;

    private String notes;

    private String dismissalReason;

    private boolean createFollowUpActivity; // When true, links to Module 86 follow-up
}

