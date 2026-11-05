package com.hyrrapp.modules.search.personalization.service;

import com.hyrrapp.modules.search.dto.CandidateSearchDtos.JobSearchResultDto;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.SearchPreferencesDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Deterministic personalized relevance optimization engine for monolithic execution (Module 71).
 */
@Slf4j
@Component
public class PersonalizedRelevanceOptimizer {

    public static final double MAX_TOTAL_BOOST = 20.0;
    public static final double MAX_LOCATION_BOOST = 5.0;
    public static final double MAX_EMPLOYMENT_BOOST = 3.0;
    public static final double MAX_EXPERIENCE_BOOST = 4.0;
    public static final double MAX_SKILL_BOOST = 8.0;
    public static final double MAX_INDUSTRY_BOOST = 3.0;

    public double calculateJobBoost(
            JobSearchResultDto job,
            SearchPreferencesDto preferences,
            String explicitLocation,
            String explicitWorkMode,
            String explicitEmploymentType,
            List<String> reasonsOut
    ) {
        if (job == null || preferences == null || !preferences.isPersonalizationEnabled()) {
            return 0.0;
        }

        double totalBoost = 0.0;

        // 1. Location
        if (explicitLocation == null || explicitLocation.isBlank()) {
            if (preferences.getPreferredLocations() != null && !preferences.getPreferredLocations().isEmpty()) {
                String jobLoc = job.getLocation() != null ? job.getLocation().toLowerCase(Locale.ROOT) : "";
                for (String prefLoc : preferences.getPreferredLocations()) {
                    if (prefLoc != null && !prefLoc.isBlank() && jobLoc.contains(prefLoc.toLowerCase(Locale.ROOT))) {
                        double weight = preferences.getLocationBoostWeight() != null ? preferences.getLocationBoostWeight() : 0.25;
                        double locBoost = Math.min(MAX_LOCATION_BOOST, weight * 20.0);
                        totalBoost += locBoost;
                        if (reasonsOut != null) reasonsOut.add("Preferred location matched: " + prefLoc);
                        break;
                    }
                }
            }
        }

        // 2. Employment Type
        if (explicitEmploymentType == null || explicitEmploymentType.isBlank()) {
            if (preferences.getPreferredEmploymentTypes() != null && !preferences.getPreferredEmploymentTypes().isEmpty()) {
                String jobEmp = job.getEmploymentType() != null ? job.getEmploymentType().toUpperCase(Locale.ROOT) : "";
                for (String prefEmp : preferences.getPreferredEmploymentTypes()) {
                    if (prefEmp != null && jobEmp.contains(prefEmp.toUpperCase(Locale.ROOT))) {
                        double weight = preferences.getEmploymentBoostWeight() != null ? preferences.getEmploymentBoostWeight() : 0.20;
                        double empBoost = Math.min(MAX_EMPLOYMENT_BOOST, weight * 15.0);
                        totalBoost += empBoost;
                        if (reasonsOut != null) reasonsOut.add("Preferred employment type matched: " + prefEmp);
                        break;
                    }
                }
            }
        }

        // 3. Skills
        if (preferences.getPreferredSkills() != null && !preferences.getPreferredSkills().isEmpty() && job.getSkills() != null) {
            List<String> jobSkills = job.getSkills().stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
            int matched = 0;
            for (String ps : preferences.getPreferredSkills()) {
                if (ps != null && jobSkills.contains(ps.toLowerCase(Locale.ROOT))) {
                    matched++;
                }
            }
            if (matched > 0) {
                double ratio = (double) matched / Math.max(1, preferences.getPreferredSkills().size());
                double weight = preferences.getSkillBoostWeight() != null ? preferences.getSkillBoostWeight() : 0.35;
                double skillBoost = Math.min(MAX_SKILL_BOOST, ratio * weight * 25.0);
                totalBoost += skillBoost;
                if (reasonsOut != null) reasonsOut.add("Matched " + matched + " preferred skill(s)");
            }
        }

        return Math.min(MAX_TOTAL_BOOST, totalBoost);
    }
}

