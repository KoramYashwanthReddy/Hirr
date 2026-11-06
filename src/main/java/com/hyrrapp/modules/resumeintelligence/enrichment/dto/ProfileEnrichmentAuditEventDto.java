package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentAuditAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnrichmentAuditEventDto {
    private Long id;
    private Long enrichmentId;
    private Long candidateId;
    private Long actorId;
    private EnrichmentAuditAction actionType;
    private String fieldIdentifier;
    private String details;
    private LocalDateTime createdAt;
}

