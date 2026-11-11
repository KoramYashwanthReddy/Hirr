package com.hyrrapp.modules.referral.superadmin.fraud.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAssignCaseRequest {

    @NotNull(message = "Assigned user ID is required")
    private Long assignedToUserId;

    private String assignedToUserEmail;
    private String assignmentNotes;
}

