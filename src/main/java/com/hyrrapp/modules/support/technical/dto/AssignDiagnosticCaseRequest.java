package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignDiagnosticCaseRequest {

    private String assignedEngineerId;

    private String assignedEngineerName;

    private String owningTeamId;

    private String owningTeamName;
}

