package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationalActivityEventDto {
    private String eventId;
    private String ticketReference;
    private String eventType;
    private String summary;
    private String details;
    private String actorEmail;
    private String actorName;
    private Instant timestamp;
    private String severity; // CRITICAL, WARNING, INFO
}

