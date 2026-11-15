package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LinkCaseRequest {

    @NotBlank(message = "Case ID is required")
    private String caseId;

    private String caseReference;
    private String caseTitle;
    private String relationshipType;
    private String rationale;
}
