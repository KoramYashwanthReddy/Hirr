package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingPlaybookStepDto {
    private String stepId;
    private String playbookId;
    private Integer stepOrder;
    private String title;
    private String instruction;
    private String expectedObservation;
    private String verificationType;
}

