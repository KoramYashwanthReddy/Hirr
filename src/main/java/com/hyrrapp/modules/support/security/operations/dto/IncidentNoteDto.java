package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentNoteDto {

    private Long id;
    private String incidentReference;
    private String author;
    private String noteCategory;
    private String content;
    private Boolean isRestricted;
    private OffsetDateTime createdAt;
}

