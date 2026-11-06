package com.hyrrapp.modules.resumeintelligence.contact.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;

public interface ResumeContactExtractionService {

    ExtractedContactProfileDto extractContact(UserPrincipal principal, Long documentId);

    ExtractedContactProfileDto getContactForDocument(UserPrincipal principal, Long documentId);

    ExtractedContactProfileDto getContactForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

