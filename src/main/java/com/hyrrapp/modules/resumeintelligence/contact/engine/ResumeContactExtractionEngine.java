package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactProfile;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;

import java.util.List;

/**
 * Deterministic engine for extracting candidate contact and personal identity information.
 */
public interface ResumeContactExtractionEngine {

    ExtractedContactProfile extractContactInfo(Long resumeVersionId,
                                               Long documentId,
                                               Long candidateId,
                                               String normalizedText,
                                               List<RecognizedSection> recognizedSections);
}

