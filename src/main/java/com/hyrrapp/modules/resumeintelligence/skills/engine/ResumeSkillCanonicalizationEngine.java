package com.hyrrapp.modules.resumeintelligence.skills.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedQualificationsProfile;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.skills.model.ResumeSkillCanonicalizationProfile;

import java.util.List;

/**
 * Deterministic engine for extracting skill terms from resume content
 * and canonicalizing them against the enterprise skill taxonomy.
 */
public interface ResumeSkillCanonicalizationEngine {

    /**
     * Canonicalizes skills from recognized resume sections, adapted full text,
     * and extracted project qualifications.
     *
     * @param fullText adapted linearized resume text from Module 05
     * @param sections recognized resume sections from Module 06
     * @param qualifications extracted qualifications (projects) from Module 09
     * @param documentId user document ID
     * @param resumeVersionId resume version ID
     * @param candidateId candidate ID
     * @return fully populated ResumeSkillCanonicalizationProfile
     */
    ResumeSkillCanonicalizationProfile canonicalizeSkills(
            String fullText,
            List<RecognizedSection> sections,
            ExtractedQualificationsProfile qualifications,
            Long documentId,
            Long resumeVersionId,
            Long candidateId
    );
}

