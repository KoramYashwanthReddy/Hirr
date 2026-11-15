package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartOnboardingRequest {

    @NotNull(message = "companyId is required")
    private Long companyId;

    private String templateId; // If null, auto-selected based on company segment

    private Long assignedOwnerId;

    private String assignedOwnerName;

    private LocalDateTime targetCompletionDate;
}

