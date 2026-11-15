package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBlockerRequest {

    private String milestoneId;

    @NotBlank(message = "category is required")
    private String category; // TECHNICAL, VERIFICATION_PENDING, CUSTOMER_UNRESPONSIVE, PRODUCT_LIMITATION, CONTRACTUAL

    @NotBlank(message = "description is required")
    private String description;

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    private Long assignedOwnerId;

    private String assignedOwnerName;
}

