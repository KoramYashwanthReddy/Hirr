package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateResponseRequestDto {

    private Long departmentParticipationId;

    @NotBlank(message = "Department name is required")
    private String departmentName;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    @Builder.Default
    private String priority = "P2_HIGH"; // P1_CRITICAL, P2_HIGH, P3_MEDIUM, P4_LOW

    private String assignedToId;
    private String assignedToName;
    private String assignedToEmail;
    private LocalDateTime dueAt;
}

