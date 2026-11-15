package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateIncidentTaskRequest {

    private String title;
    private String description;
    private String status;
    private String priority;
    private String assignedToId;
    private String assignedToName;
    private String assignedTeam;
    private LocalDateTime dueAt;
}

