package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteIncidentTaskRequest {

    private String completionNotes;
}

