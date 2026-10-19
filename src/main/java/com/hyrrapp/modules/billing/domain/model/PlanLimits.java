package com.hyrrapp.modules.billing.domain.model;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable Value Object representing entitlement and quota limits associated with a plan.
 */
public final class PlanLimits implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static final int UNLIMITED = Integer.MAX_VALUE;

    private final int maxActiveJobs;
    private final int maxCandidateSearches;
    private final int maxTeamSeats;
    private final Map<String, Object> rawLimits;

    public PlanLimits(int maxActiveJobs, int maxCandidateSearches, int maxTeamSeats, Map<String, Object> rawLimits) {
        this.maxActiveJobs = Math.max(0, maxActiveJobs);
        this.maxCandidateSearches = Math.max(0, maxCandidateSearches);
        this.maxTeamSeats = Math.max(1, maxTeamSeats);
        this.rawLimits = rawLimits != null ? Collections.unmodifiableMap(rawLimits) : Collections.emptyMap();
    }

    public static PlanLimits fromJson(String json) {
        return fromJson(json, "", "");
    }

    public static PlanLimits defaults() {
        return defaultForTier("", "");
    }

    public String toJson() {
        try {
            if (rawLimits != null && !rawLimits.isEmpty()) {
                return MAPPER.writeValueAsString(rawLimits);
            }
            return MAPPER.writeValueAsString(Map.of(
                    "maxActiveJobs", maxActiveJobs,
                    "maxCandidateSearches", maxCandidateSearches,
                    "maxTeamSeats", maxTeamSeats
            ));
        } catch (Exception e) {
            return "{}";
        }
    }

    public static PlanLimits fromJson(String json, String planCode, String planName) {
        if (json != null && !json.isBlank()) {
            try {
                Map<String, Object> map = MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
                int jobs = parseLimit(map.getOrDefault("jobPostings", map.get("jobs")), 5);
                int searches = parseLimit(map.getOrDefault("candidateSearches", map.get("searches")), 50);
                int seats = parseLimit(map.getOrDefault("teamSeats", map.get("seats")), 1);
                return new PlanLimits(jobs, searches, seats, map);
            } catch (Exception ignored) {}
        }
        return defaultForTier(planCode, planName);
    }

    public static PlanLimits defaultForTier(String planCode, String planName) {
        String code = (planCode != null ? planCode : "").toLowerCase();
        String name = (planName != null ? planName : "").toLowerCase();

        if (code.contains("enterprise") || name.contains("enterprise") || code.contains("business") || name.contains("business")) {
            return new PlanLimits(UNLIMITED, UNLIMITED, UNLIMITED, Map.of("tier", "ENTERPRISE"));
        }
        if (code.contains("pro") || name.contains("pro") || code.contains("growth") || name.contains("growth")) {
            return new PlanLimits(50, 500, 10, Map.of("tier", "PROFESSIONAL"));
        }
        if (code.contains("starter") || name.contains("starter") || code.contains("basic") || name.contains("basic")) {
            return new PlanLimits(15, 100, 3, Map.of("tier", "STARTER"));
        }
        return new PlanLimits(5, 25, 1, Map.of("tier", "FREE"));
    }

    private static int parseLimit(Object val, int fallback) {
        if (val == null) return fallback;
        String s = String.valueOf(val).trim();
        if ("unlimited".equalsIgnoreCase(s) || "-1".equals(s) || "infinite".equalsIgnoreCase(s)) {
            return UNLIMITED;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public boolean canPostJob(int currentActiveJobs) {
        return currentActiveJobs < maxActiveJobs;
    }

    public boolean canSearchCandidates(int currentSearches) {
        return currentSearches < maxCandidateSearches;
    }

    public boolean canAddSeat(int currentSeats) {
        return currentSeats < maxTeamSeats;
    }

    public boolean isUnlimitedJobs() {
        return maxActiveJobs == UNLIMITED;
    }

    public int getMaxActiveJobs() {
        return maxActiveJobs;
    }

    public int getMaxCandidateSearches() {
        return maxCandidateSearches;
    }

    public int getMaxTeamSeats() {
        return maxTeamSeats;
    }

    public Map<String, Object> getRawLimits() {
        return rawLimits;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PlanLimits that = (PlanLimits) o;
        return maxActiveJobs == that.maxActiveJobs &&
                maxCandidateSearches == that.maxCandidateSearches &&
                maxTeamSeats == that.maxTeamSeats;
    }

    @Override
    public int hashCode() {
        return Objects.hash(maxActiveJobs, maxCandidateSearches, maxTeamSeats);
    }

    @Override
    public String toString() {
        return "PlanLimits{jobs=" + (isUnlimitedJobs() ? "unlimited" : maxActiveJobs) +
                ", searches=" + maxCandidateSearches + ", seats=" + maxTeamSeats + "}";
    }
}
