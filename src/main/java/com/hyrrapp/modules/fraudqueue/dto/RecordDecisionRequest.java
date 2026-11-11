package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordDecisionRequest {

    @NotNull(message = "Decision type is required")
    private DecisionType decisionType;

    @NotBlank(message = "Rationale is required")
    private String rationale;

    private String evidenceConsidered;
    private String decisionNotes;
}

