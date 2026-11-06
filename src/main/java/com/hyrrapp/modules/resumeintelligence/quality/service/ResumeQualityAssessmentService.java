package com.hyrrapp.modules.resumeintelligence.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;

public interface ResumeQualityAssessmentService {

    ResumeQualityAssessmentProfileDto assessQuality(UserPrincipal principal, Long documentId);

    ResumeQualityAssessmentProfileDto getAssessmentForDocument(UserPrincipal principal, Long documentId);

    ResumeQualityAssessmentProfileDto getAssessmentForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

