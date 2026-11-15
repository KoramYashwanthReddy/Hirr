package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignResponseRequestDto {

    @NotBlank(message = "Assigned user ID is required")
    private String assignedToId;

    @NotBlank(message = "Assigned user name is required")
    private String assignedToName;

    private String assignedToEmail;
}

