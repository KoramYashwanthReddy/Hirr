package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentTimelineEntryDto {
    private Long id;
    private String incidentReference;
    private String entryType;
    private String title;
    private String description;
    private String actor;
    private String actorRole;
    private Instant createdAt;
}

