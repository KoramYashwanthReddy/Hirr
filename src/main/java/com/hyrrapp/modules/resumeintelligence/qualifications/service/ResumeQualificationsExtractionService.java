package com.hyrrapp.modules.resumeintelligence.qualifications.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;

public interface ResumeQualificationsExtractionService {

    ExtractedQualificationsProfileDto extractQualifications(UserPrincipal principal, Long documentId);

    ExtractedQualificationsProfileDto getQualificationsForDocument(UserPrincipal principal, Long documentId);

    ExtractedQualificationsProfileDto getQualificationsForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

