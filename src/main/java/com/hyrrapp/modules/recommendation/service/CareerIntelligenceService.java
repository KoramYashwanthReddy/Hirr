package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillCreateRequest;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillUpdateRequest;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillMatchResultDto;

import java.util.Collection;
import java.util.List;

/**
 * Service contract providing structured, validated career profile signals, skill intelligence,
 * and deterministic skill-to-job matching for recommendation engines.
 */
public interface CareerIntelligenceService {

    /**
     * Builds and returns a unified career intelligence summary for the given user.
     *
     * @param userId target user ID
     * @return structured career intelligence summary
     */
    CareerIntelligenceSummaryDto getCareerIntelligenceSummary(Long userId);

    /**
     * Retrieves all recorded skills for the given user with proficiency and verification status.
     *
     * @param userId target user ID
     * @return list of user skills
     */
    List<UserSkillDto> getUserSkills(Long userId);

    /**
     * Adds a canonical skill to the user's profile with proficiency and evidence evaluation.
     *
     * @param userId  target user ID
     * @param request skill creation payload
     * @return created user skill DTO
     */
    UserSkillDto addSkill(Long userId, UserSkillCreateRequest request);

    /**
     * Updates an existing user skill's proficiency, experience, or primary flag.
     *
     * @param userId      target user ID
     * @param userSkillId user skill ID
     * @param request     update payload
     * @return updated user skill DTO
     */
    UserSkillDto updateSkill(Long userId, Long userSkillId, UserSkillUpdateRequest request);

    /**
     * Removes a skill association from the user's profile.
     *
     * @param userId      target user ID
     * @param userSkillId user skill ID
     */
    void removeSkill(Long userId, Long userSkillId);

    /**
     * Matches the user's effective skills against a job posting's required/preferred skills.
     *
     * @param userId target user ID
     * @param jobId  job posting ID
     * @return deterministic skill match analysis
     */
    SkillMatchResultDto matchSkillsToJob(Long userId, Long jobId);

    /**
     * Matches the user's skills against arbitrary collections of required and preferred skills.
     *
     * @param userId          target user ID
     * @param requiredSkills  collection of required skill names
     * @param preferredSkills collection of preferred skill names
     * @return deterministic skill match analysis
     */
    SkillMatchResultDto matchSkillsToRequirements(Long userId, Collection<String> requiredSkills, Collection<String> preferredSkills);

    /**
     * Invalidates cached career intelligence entries for the given user.
     *
     * @param userId target user ID
     */
    void invalidateCareerIntelligenceCache(Long userId);
}
