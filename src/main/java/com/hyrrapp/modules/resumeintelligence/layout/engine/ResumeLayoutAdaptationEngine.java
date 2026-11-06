package com.hyrrapp.modules.resumeintelligence.layout.engine;

import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;

/**
 * Deterministic engine for layout adaptation, column linearization,
 * header/footer stripping, and format compatibility analysis.
 */
public interface ResumeLayoutAdaptationEngine {

    /**
     * Adapts layout and linearizes text from an in-memory ExtractionResult.
     *
     * @param extractionResult extracted resume document payload
     * @return layout adaptation result with linearized text and structural blocks
     */
    LayoutAdaptationResult adaptLayout(ExtractionResult extractionResult);

    /**
     * Adapts layout and linearizes text from a persisted ResumeExtractionResultEntity.
     *
     * @param entity persisted extraction entity
     * @return layout adaptation result with linearized text and structural blocks
     */
    LayoutAdaptationResult adaptLayoutFromEntity(ResumeExtractionResultEntity entity);
}

