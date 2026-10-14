package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StageSubmissionRequest {

    @NotBlank(message = "Stage key is required")
    private String stageKey;

    @AssertTrue(message = "You must accept the truthfulness declaration before submitting")
    @JsonProperty("declarationAccepted")
    private boolean declarationAccepted;

    @Size(max = 2000, message = "Submission notes cannot exceed 2000 characters")
    private String submissionNotes;

    @Builder.Default
    private Map<String, Object> stageData = new HashMap<>();

    @Builder.Default
    private List<Long> evidenceDocumentIds = new ArrayList<>();
}
