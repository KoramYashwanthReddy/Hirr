package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;

import java.util.Map;
import java.util.Set;

/**
 * Clean integration contract exposing behavioral interest vectors to downstream
 * recommendation modules (Module 09: Profile/Career, Module 11: Jobs, Module 13: Companies,
 * Module 14: People, Module 15: Skills/Learning).
 */
public interface RecommendationInterestSignalProvider {

    /**
     * Returns normalized skill affinity scores (0-100) for the given user.
     */
    Map<String, Integer> getSkillAffinities(Long userId);

    /**
     * Returns normalized category affinity scores (0-100) for the given user.
     */
    Map<String, Integer> getCategoryAffinities(Long userId);

    /**
     * Returns top preferred job titles for the given user.
     */
    Set<String> getPreferredJobTitles(Long userId);

    /**
     * Returns preferred locations for the given user.
     */
    Set<String> getPreferredLocations(Long userId);

    /**
     * Returns preferred work modes for the given user.
     */
    Set<String> getPreferredWorkModes(Long userId);

    /**
     * Returns primary behavioral intent.
     */
    BehavioralIntent getPrimaryIntent(Long userId);

    /**
     * Checks if a target entity is suppressed by explicit negative feedback or dismissals.
     */
    boolean isTargetSuppressed(Long userId, RecommendationCategory category, Long targetId);
}
