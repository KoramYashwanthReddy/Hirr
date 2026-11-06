package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerEnrichmentRequest {
    private Long stagingId;
    private String notes;
}

