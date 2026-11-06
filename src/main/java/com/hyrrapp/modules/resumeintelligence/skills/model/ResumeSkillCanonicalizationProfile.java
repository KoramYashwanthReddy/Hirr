package com.hyrrapp.modules.resumeintelligence.skills.model;

import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillCanonicalizationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregated domain model representing the canonicalized skill extraction output for a resume version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeSkillCanonicalizationProfile {

    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private SkillCanonicalizationStatus status;

    @Builder.Default
    private List<CanonicalSkillMatch> canonicalSkills = new ArrayList<>();

    @Builder.Default
    private List<AmbiguousSkillMatch> ambiguousSkills = new ArrayList<>();

    @Builder.Default
    private List<UnrecognizedSkillTerm> unrecognizedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private LocalDateTime extractedAt;
}

