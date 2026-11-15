package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentEventDto {

    private Long id;
    private String incidentReference;
    private String eventType;
    private String previousValue;
    private String newValue;
    private String actor;
    private String description;
    private OffsetDateTime createdAt;
}

