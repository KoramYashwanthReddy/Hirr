package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingPlaybookDto {
    private String playbookId;
    private String title;
    private String description;
    private String category;
    private String applicableStatus;
    private Integer version;
    private Boolean isActive;
    private List<TroubleshootingPlaybookStepDto> steps;
}

