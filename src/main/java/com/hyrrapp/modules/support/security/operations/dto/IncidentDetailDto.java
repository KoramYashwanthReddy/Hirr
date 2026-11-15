package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentDetailDto {

    private SecurityIncidentDto incident;
    private List<IncidentEventDto> timeline;
    private List<IncidentNoteDto> notes;
    private List<IncidentActionDto> actions;
}

