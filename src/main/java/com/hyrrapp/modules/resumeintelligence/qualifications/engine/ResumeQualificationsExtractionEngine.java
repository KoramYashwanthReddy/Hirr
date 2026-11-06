package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedQualificationsProfile;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;

import java.util.List;

/**
 * Deterministic extraction engine for education, certification, project, and language records.
 */
public interface ResumeQualificationsExtractionEngine {

    ExtractedQualificationsProfile extractQualifications(
            Long resumeVersionId,
            Long documentId,
            Long candidateId,
            String fullText,
            List<RecognizedSection> sections
    );
}

