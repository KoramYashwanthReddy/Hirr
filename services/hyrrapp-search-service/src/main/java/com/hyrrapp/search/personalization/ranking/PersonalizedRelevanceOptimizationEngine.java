package com.hyrrapp.search.personalization.ranking;

import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.personalization.dto.PersonalizationBoostResult;
import com.hyrrapp.search.personalization.dto.SearchPreferencesDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Deterministic Personalized Relevance Optimization Engine (Module 71).
 * <p>
 * Core guarantees:
 * <ul>
 *   <li>Operates strictly on authorized, eligible candidates already retrieved.</li>
 *   <li>Never overrides explicit query parameters (explicit criteria strictly take precedence over saved preferences).</li>
 *   <li>Baseline relevance score ($S_{\text{base}}$) is preserved and kept distinct from personalization adjustment ($B_{\text{pers}}$).</li>
 *   <li>Total personalization boost is strictly bounded to $[0.0, 20.0]$ points.</li>
 *   <li>Effective score is clamped to $[0.0, 100.0]$.</li>
 *   <li>Generates transparent, human-readable explanations for all applied preference adjustments.</li>
 *   <li>Deterministic: Identical preferences, queries, and item attributes always yield identical scores.</li>
 * </ul>
 */
@Slf4j
@Component
public class PersonalizedRelevanceOptimizationEngine {

    public static final double MAX_TOTAL_BOOST = 20.0;
    public static final double MAX_LOCATION_BOOST = 5.0;
    public static final double MAX_EMPLOYMENT_BOOST = 3.0;
    public static final double MAX_EXPERIENCE_BOOST = 4.0;
    public static final double MAX_SKILL_BOOST = 8.0;
    public static final double MAX_INDUSTRY_BOOST = 3.0;

    /**
     * Calculates personalized relevance boost for a job result given the user's active preferences
     * and the current search's explicit query criteria.
     */
    public PersonalizationBoostResult calculateJobBoost(
            JobSearchResultDto job,
            double baselineScore,
            SearchPreferencesDto preferences,
            String explicitLocation,
            String explicitWorkMode,
            String explicitEmploymentType,
            String explicitSkills
    ) {
        if (job == null) {
            return PersonalizationBoostResult.builder()
                    .baselineScore(baselineScore)
                    .boostAmount(0.0)
                    .effectiveScore(clampScore(baselineScore))
                    .build();
        }

        if (preferences == null || !preferences.isPersonalizationEnabled()) {
            return PersonalizationBoostResult.builder()
                    .baselineScore(baselineScore)
                    .boostAmount(0.0)
                    .effectiveScore(clampScore(baselineScore))
                    .matchReasons(List.of("Personalization is disabled by user"))
                    .build();
        }

        double totalBoost = 0.0;
        List<String> matchReasons = new ArrayList<>();
        List<String> suppressedPreferences = new ArrayList<>();

        // 1. Location Preferences
        if (explicitLocation != null && !explicitLocation.isBlank()) {
            suppressedPreferences.add("Preferred location boost suppressed by explicit query location filter: '" + explicitLocation + "'");
        } else if (preferences.getPreferredLocations() != null && !preferences.getPreferredLocations().isEmpty()) {
            boolean matchedLoc = false;
            String jobLoc = job.getLocation() != null ? job.getLocation().toLowerCase(Locale.ROOT) : "";
            for (String prefLoc : preferences.getPreferredLocations()) {
                if (prefLoc != null && !prefLoc.isBlank() && jobLoc.contains(prefLoc.toLowerCase(Locale.ROOT))) {
                    double weight = preferences.getLocationBoostWeight() != null ? preferences.getLocationBoostWeight() : 0.25;
                    double locBoost = Math.min(MAX_LOCATION_BOOST, weight * 20.0);
                    totalBoost += locBoost;
                    matchReasons.add(String.format(Locale.ROOT, "Matches preferred location '%s' (+%.1f pts)", prefLoc, locBoost));
                    matchedLoc = true;
                    break;
                }
            }
            if (!matchedLoc && preferences.isRemoteOnly()) {
                if (job.getWorkMode() != null && job.getWorkMode().equalsIgnoreCase("REMOTE")) {
                    double remBoost = 3.0;
                    totalBoost += remBoost;
                    matchReasons.add(String.format(Locale.ROOT, "Matches preferred remote-only setting (+%.1f pts)", remBoost));
                }
            }
        }

        // 2. Employment Type Preferences
        if (explicitEmploymentType != null && !explicitEmploymentType.isBlank()) {
            suppressedPreferences.add("Preferred employment type boost suppressed by explicit query filter: '" + explicitEmploymentType + "'");
        } else if (preferences.getPreferredEmploymentTypes() != null && !preferences.getPreferredEmploymentTypes().isEmpty()) {
            String jobEmp = job.getEmploymentType() != null ? job.getEmploymentType().toUpperCase(Locale.ROOT) : "";
            for (String prefEmp : preferences.getPreferredEmploymentTypes()) {
                if (prefEmp != null && jobEmp.contains(prefEmp.toUpperCase(Locale.ROOT))) {
                    double weight = preferences.getEmploymentBoostWeight() != null ? preferences.getEmploymentBoostWeight() : 0.20;
                    double empBoost = Math.min(MAX_EMPLOYMENT_BOOST, weight * 15.0);
                    totalBoost += empBoost;
                    matchReasons.add(String.format(Locale.ROOT, "Matches preferred employment type '%s' (+%.1f pts)", prefEmp, empBoost));
                    break;
                }
            }
        }

        // 3. Experience Preferences
        if (job.getExperienceLevel() != null) {
            Double minPref = preferences.getMinExperienceYears();
            Double maxPref = preferences.getMaxExperienceYears();
            if (minPref != null && maxPref != null) {
                double parsedExp = parseExperienceYears(job.getExperienceLevel());
                if (parsedExp >= minPref && parsedExp <= maxPref) {
                    double weight = preferences.getExperienceBoostWeight() != null ? preferences.getExperienceBoostWeight() : 0.20;
                    double expBoost = Math.min(MAX_EXPERIENCE_BOOST, weight * 20.0);
                    totalBoost += expBoost;
                    matchReasons.add(String.format(Locale.ROOT, "Experience level aligns with preferred range [%.0f - %.0f yrs] (+%.1f pts)", minPref, maxPref, expBoost));
                }
            }
        }

        // 4. Skills Preferences
        if (explicitSkills != null && !explicitSkills.isBlank()) {
            suppressedPreferences.add("Preferred skill boost suppressed by explicit query skill filter: '" + explicitSkills + "'");
        } else if (preferences.getPreferredSkills() != null && !preferences.getPreferredSkills().isEmpty() && job.getSkills() != null) {
            List<String> jobSkills = job.getSkills().stream()
                    .filter(Objects::nonNull)
                    .map(s -> s.toLowerCase(Locale.ROOT))
                    .toList();

            List<String> matchedPrefSkills = new ArrayList<>();
            for (String prefSkill : preferences.getPreferredSkills()) {
                if (prefSkill != null && jobSkills.contains(prefSkill.toLowerCase(Locale.ROOT))) {
                    matchedPrefSkills.add(prefSkill);
                }
            }

            if (!matchedPrefSkills.isEmpty()) {
                double ratio = (double) matchedPrefSkills.size() / Math.max(1, preferences.getPreferredSkills().size());
                double weight = preferences.getSkillBoostWeight() != null ? preferences.getSkillBoostWeight() : 0.35;
                double skillBoost = Math.min(MAX_SKILL_BOOST, ratio * weight * 25.0);
                totalBoost += skillBoost;
                matchReasons.add(String.format(Locale.ROOT, "Matches %d preferred skill(s) [%s] (+%.1f pts)",
                        matchedPrefSkills.size(), String.join(", ", matchedPrefSkills), skillBoost));
            }
        }

        // 5. Industry / Department Preferences
        if (preferences.getPreferredDepartments() != null && !preferences.getPreferredDepartments().isEmpty()) {
            // Evaluated if job department aligns
            for (String prefDept : preferences.getPreferredDepartments()) {
                if (prefDept != null && job.getTitle() != null && job.getTitle().toLowerCase(Locale.ROOT).contains(prefDept.toLowerCase(Locale.ROOT))) {
                    double weight = preferences.getIndustryBoostWeight() != null ? preferences.getIndustryBoostWeight() : 0.15;
                    double indBoost = Math.min(MAX_INDUSTRY_BOOST, weight * 20.0);
                    totalBoost += indBoost;
                    matchReasons.add(String.format(Locale.ROOT, "Job title aligns with preferred department '%s' (+%.1f pts)", prefDept, indBoost));
                    break;
                }
            }
        }

        // Enforce maximum bounded boost
        totalBoost = Math.min(MAX_TOTAL_BOOST, totalBoost);
        double effectiveScore = clampScore(baselineScore + totalBoost);

        return PersonalizationBoostResult.builder()
                .baselineScore(baselineScore)
                .boostAmount(totalBoost)
                .effectiveScore(effectiveScore)
                .matchReasons(matchReasons)
                .suppressedPreferences(suppressedPreferences)
                .build();
    }

    private double clampScore(double score) {
        if (Double.isNaN(score) || Double.isInfinite(score)) return 0.0;
        return Math.max(0.0, Math.min(100.0, score));
    }

    private double parseExperienceYears(String expLevel) {
        if (expLevel == null) return 0.0;
        String s = expLevel.toLowerCase(Locale.ROOT);
        if (s.contains("entry") || s.contains("junior")) return 1.0;
        if (s.contains("mid")) return 4.0;
        if (s.contains("senior")) return 7.0;
        if (s.contains("lead") || s.contains("principal")) return 10.0;
        if (s.contains("executive") || s.contains("director")) return 15.0;

        // Try extracting first integer
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(s);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group());
            } catch (Exception ignored) {}
        }
        return 3.0; // default assumption
    }
}

