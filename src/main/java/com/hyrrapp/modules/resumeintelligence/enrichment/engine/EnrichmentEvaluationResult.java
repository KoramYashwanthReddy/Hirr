package com.hyrrapp.modules.resumeintelligence.enrichment.engine;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnrichmentEvaluationResult {

    @Builder.Default
    private List<ProposedFieldChange> fieldChanges = new ArrayList<>();

    @Builder.Default
    private List<ProposedConflict> conflicts = new ArrayList<>();

    private int fieldsExaminedCount;
    private int fieldsAddedCount;
    private int fieldsUpdatedCount;
    private int conflictsCount;
    private int duplicatesSkippedCount;
}

