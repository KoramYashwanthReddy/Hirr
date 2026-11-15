package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LinkRelatedIncidentRequest {

    @NotNull(message = "Target incident ID is required")
    private Long targetIncidentId;

    @Builder.Default
    private String relationshipType = "RELATES_TO";

    private String rationale;
}

