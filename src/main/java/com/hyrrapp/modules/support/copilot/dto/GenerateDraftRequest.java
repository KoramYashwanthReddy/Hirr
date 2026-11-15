package com.hyrrapp.modules.support.copilot.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateDraftRequest {
    @Size(max = 2000, message = "Agent instructions cannot exceed 2000 characters")
    private String agentInstructions;
    private String tone; // PROFESSIONAL, EMPATHETIC, TECHNICAL_CONCISE
    private List<String> includeMissingInfoFindingIds;
    private List<String> groundWithArticleIds;
}

