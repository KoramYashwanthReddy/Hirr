package com.hyrrapp.modules.referral.dispute.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignDisputeRequest {

    @NotNull(message = "Assigned user ID is required")
    private Long assignedToUserId;

    private String assignmentNote;
}

