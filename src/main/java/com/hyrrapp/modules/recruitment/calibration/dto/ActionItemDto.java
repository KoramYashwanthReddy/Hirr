package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionItemDto {

    private Long id;
    private Long workspaceId;
    private Long topicId;
    private String title;
    private Long assignedToUserId;
    private String assignedToName;
    private LocalDateTime dueDate;
    private String status;
    private String resolutionNotes;
    private LocalDateTime resolvedAt;
    private Long createdByUserId;
    private String createdByName;
    private LocalDateTime createdAt;
}
