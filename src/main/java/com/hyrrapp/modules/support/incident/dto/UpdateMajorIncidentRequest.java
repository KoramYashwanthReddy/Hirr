package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateMajorIncidentRequest {

    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @Size(max = 1000, message = "Summary must not exceed 1000 characters")
    private String summary;

    private String description;
    private String category;
    private String priority;
    private String affectedService;

    // Concurrency control
    private Long expectedVersion;
}

