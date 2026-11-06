package com.hyrrapp.modules.resumeintelligence.skills.dto;

import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillCanonicalizationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeSkillCanonicalizationProfileDto {

    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private SkillCanonicalizationStatus status;
    private int canonicalSkillsCount;
    private int ambiguousSkillsCount;
    private int unrecognizedSkillsCount;
    private List<CanonicalSkillMatchDto> canonicalSkills;
    private List<AmbiguousSkillMatchDto> ambiguousSkills;
    private List<UnrecognizedSkillTermDto> unrecognizedSkills;
    private List<String> warnings;
    private long durationMs;
    private LocalDateTime extractedAt;
}

