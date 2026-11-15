package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RestoreVersionResultDto {
    private String configId;
    private int sourceVersionNumber;
    private int resultingVersionNumber; // If published immediately
    private int newDraftRevision;       // If created as draft
    private String lifecycleState;
    private String message;
    private boolean published;
}

