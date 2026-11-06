package com.hyrrapp.modules.resumeintelligence.enrichment.engine;

import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.resumeintelligence.review.dto.StagedProfileData;

public interface ProfileEnrichmentPolicyEngine {

    EnrichmentEvaluationResult evaluate(CandidateProfileDto existingProfile, StagedProfileData stagedData);

    String normalizeText(String text);

    String normalizeSkillName(String skill);

    String normalizeCompanyName(String company);

    String normalizeJobTitle(String title);

    boolean areSkillsEquivalent(String skillA, String skillB);

    boolean areCompaniesEquivalent(String companyA, String companyB);

    boolean areJobTitlesEquivalent(String titleA, String titleB);
}

