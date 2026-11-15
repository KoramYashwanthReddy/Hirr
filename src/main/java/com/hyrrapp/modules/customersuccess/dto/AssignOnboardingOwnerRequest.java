package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignOnboardingOwnerRequest {

    @NotNull(message = "newOwnerId is required")
    private Long newOwnerId;

    private String newOwnerName;

    private String reason;
}

