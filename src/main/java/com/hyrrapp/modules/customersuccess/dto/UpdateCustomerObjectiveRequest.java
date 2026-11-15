package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCustomerObjectiveRequest {
    private String title;
    private String description;
    private String status; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
    private String priority;
    private LocalDateTime targetDate;
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private String completionNotes;
}

