package com.hyrrapp.modules.support.sla.compliance.action.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionCompletionRequest {

    @NotBlank(message = "Completion notes are required")
    private String completionNotes;

    private List<String> completionEvidenceReferences;
}

