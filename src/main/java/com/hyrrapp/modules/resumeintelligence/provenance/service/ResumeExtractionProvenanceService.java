package com.hyrrapp.modules.resumeintelligence.provenance.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto;

public interface ResumeExtractionProvenanceService {

    ResumeProvenanceProfileDto traceProvenance(UserPrincipal principal, Long documentId);

    ResumeProvenanceProfileDto getProvenanceForDocument(UserPrincipal principal, Long documentId);

    ResumeProvenanceProfileDto getProvenanceForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

