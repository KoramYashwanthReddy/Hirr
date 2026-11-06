package com.hyrrapp.modules.resumeintelligence.section.engine;

import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.section.model.SectionRecognitionResult;

/**
 * Deterministic Finite-State-Machine engine contract for resume section recognition.
 */
public interface ResumeSectionFsmEngine {

    /**
     * Executes finite-state-machine section recognition on a Module 05 LayoutAdaptationResult.
     *
     * @param layoutResult normalized layout adaptation result
     * @return structured section recognition result
     */
    SectionRecognitionResult recognizeSections(LayoutAdaptationResult layoutResult);

    /**
     * Executes finite-state-machine section recognition directly on normalized text.
     *
     * @param resumeVersionId associated resume version ID
     * @param documentId associated user document ID
     * @param candidateId associated candidate ID
     * @param normalizedText normalized text content
     * @return structured section recognition result
     */
    SectionRecognitionResult recognizeSectionsFromText(Long resumeVersionId, Long documentId, Long candidateId, String normalizedText);
}

