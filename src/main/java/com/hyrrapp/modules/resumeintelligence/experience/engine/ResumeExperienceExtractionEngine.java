package com.hyrrapp.modules.resumeintelligence.experience.engine;

import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceProfile;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;

import java.util.List;

/**
 * Deterministic engine for extracting candidate employment history and career records.
 */
public interface ResumeExperienceExtractionEngine {

    ExtractedExperienceProfile extractExperience(Long resumeVersionId,
                                                Long documentId,
                                                Long candidateId,
                                                String normalizedText,
                                                List<RecognizedSection> recognizedSections);
}

