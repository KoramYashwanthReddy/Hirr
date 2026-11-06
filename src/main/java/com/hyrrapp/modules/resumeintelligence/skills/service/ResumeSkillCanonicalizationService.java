package com.hyrrapp.modules.resumeintelligence.skills.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;

public interface ResumeSkillCanonicalizationService {

    ResumeSkillCanonicalizationProfileDto getSkillsForDocument(UserPrincipal principal, Long documentId);

    ResumeSkillCanonicalizationProfileDto getSkillsForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);

    ResumeSkillCanonicalizationProfileDto canonicalizeSkills(UserPrincipal principal, Long documentId);
}

