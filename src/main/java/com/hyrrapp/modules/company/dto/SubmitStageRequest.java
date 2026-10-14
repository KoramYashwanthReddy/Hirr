package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitStageRequest {
    private String stageKey;
    private boolean declarationAccepted;
    private String submissionNotes;
}
