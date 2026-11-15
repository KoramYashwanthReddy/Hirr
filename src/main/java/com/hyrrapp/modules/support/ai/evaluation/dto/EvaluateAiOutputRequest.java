package com.hyrrapp.modules.support.ai.evaluation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateAiOutputRequest {

    @NotBlank(message = "ticketReference is required")
    private String ticketReference;

    @NotBlank(message = "operationType is required")
    private String operationType;

    private String requestId;

    private String companyId;

    @NotBlank(message = "proposedOutput is required")
    private String proposedOutput;

    private Double providerConfidence;

    private Double relevanceScore;

    private List<String> referencedArticleIds;

    private List<String> referencedMessageIds;

    private String proposedCategory;

    private String proposedQueue;

    private Boolean containsDestructiveActions;

    private Map<String, Object> metadata;
}

