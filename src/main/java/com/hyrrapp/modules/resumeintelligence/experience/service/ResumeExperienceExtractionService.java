package com.hyrrapp.modules.resumeintelligence.experience.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;

public interface ResumeExperienceExtractionService {

    ExtractedExperienceProfileDto extractExperience(UserPrincipal principal, Long documentId);

    ExtractedExperienceProfileDto getExperienceForDocument(UserPrincipal principal, Long documentId);

    ExtractedExperienceProfileDto getExperienceForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

