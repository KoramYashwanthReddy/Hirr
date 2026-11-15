package com.hyrrapp.modules.support.sla.compliance.action.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionProgressUpdateRequest {

    private String progressNotes;
    private String blockers;
    private CorrectiveActionStatus newStatus;
}

