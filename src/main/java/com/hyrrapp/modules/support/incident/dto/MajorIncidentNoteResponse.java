package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentNoteResponse {

    private Long id;
    private Long incidentId;
    private String noteCategory;
    private String content;
    private String authorId;
    private String authorName;
    private String authorRole;
    private LocalDateTime createdAt;
}

