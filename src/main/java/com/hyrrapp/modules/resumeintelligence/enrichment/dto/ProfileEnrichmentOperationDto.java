package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentOperationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnrichmentOperationDto {
    private Long id;
    private String enrichmentKey;
    private String idempotencyKey;
    private Long candidateId;
    private Long stagingId;
    private Long resumeVersionId;
    private Long documentId;
    private EnrichmentOperationStatus status;
    private int fieldsExaminedCount;
    private int fieldsAddedCount;
    private int fieldsUpdatedCount;
    private int conflictsCount;
    private int duplicatesSkippedCount;
    private int failuresCount;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Builder.Default
    private List<ProfileEnrichmentFieldChangeDto> fieldChanges = new ArrayList<>();

    @Builder.Default
    private List<ProfileEnrichmentConflictDto> conflicts = new ArrayList<>();
}

