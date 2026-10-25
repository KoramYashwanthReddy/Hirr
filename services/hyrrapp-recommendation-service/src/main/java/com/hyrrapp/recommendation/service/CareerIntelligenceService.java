package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.*;

import java.util.List;

public interface CareerIntelligenceService {

    List<CandidateSkillDto> getCandidateSkills(Long candidateId);

    CandidateSkillDto addSkill(Long candidateId, CandidateSkillCreateRequest request);

    CandidateSkillDto updateSkill(Long candidateId, Long skillId, CandidateSkillUpdateRequest request);

    void deleteSkill(Long candidateId, Long skillId);

    JobSkillGapAnalysisDto analyzeJobSkillGap(Long candidateId, Long jobId);

    CareerReadinessResponseDto evaluateCareerReadiness(Long candidateId, Long jobId, String targetRole);

    List<SkillRecommendationDto> getPersonalizedSkillRecommendations(Long candidateId, String targetRole, int limit);

    CareerReadinessResponseDto getLatestReadinessSnapshot(Long candidateId);
}
