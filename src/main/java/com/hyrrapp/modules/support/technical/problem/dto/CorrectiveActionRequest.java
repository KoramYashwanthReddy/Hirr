package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectiveActionRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    private String category;
    private String ownerId;
    private String ownerName;
    private String responsibleTeam;
    private String priority;
    private LocalDate targetDate;
    private String relatedHandoffId;
    private String blockers;
}
