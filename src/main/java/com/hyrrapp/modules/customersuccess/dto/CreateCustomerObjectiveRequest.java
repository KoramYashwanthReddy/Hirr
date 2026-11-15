package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomerObjectiveRequest {

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    private String priority; // LOW, NORMAL, HIGH, CRITICAL

    private LocalDateTime targetDate;

    private Long assignedOwnerId;

    private String assignedOwnerName;
}

