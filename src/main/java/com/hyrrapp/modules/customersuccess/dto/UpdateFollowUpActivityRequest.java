package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFollowUpActivityRequest {
    private String title;
    private String description;
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private LocalDateTime dueDate;
    private String priority;
    private String status; // OPEN, IN_PROGRESS, COMPLETED, CANCELLED
    private String completionNotes;
}

