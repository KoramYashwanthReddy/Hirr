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
public class IncidentNoteDto {
    private Long id;
    private String noteId;
    private String incidentReference;
    private String noteCategory;
    private String content;
    private String author;
    private String authorRole;
    private Instant createdAt;
}

