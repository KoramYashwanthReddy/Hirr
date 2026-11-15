package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaMatchingConditionsDto {

    @Builder.Default
    private List<String> priorities = new ArrayList<>();

    @Builder.Default
    private List<String> severities = new ArrayList<>();

    @Builder.Default
    private List<String> categoryCodes = new ArrayList<>();

    @Builder.Default
    private List<String> channels = new ArrayList<>();

    @Builder.Default
    private List<String> companyIds = new ArrayList<>();

    /**
     * Calculates specificity weight of matching conditions.
     * Higher weight = more specific matching criteria.
     */
    public int calculateSpecificity() {
        int weight = 0;
        if (companyIds != null && !companyIds.isEmpty()) weight += 10;
        if (categoryCodes != null && !categoryCodes.isEmpty()) weight += 5;
        if (severities != null && !severities.isEmpty()) weight += 3;
        if (priorities != null && !priorities.isEmpty()) weight += 2;
        if (channels != null && !channels.isEmpty()) weight += 1;
        return weight;
    }

    public boolean matches(String priority, String severity, String categoryCode, String channel, String companyId) {
        if (companyIds != null && !companyIds.isEmpty()) {
            if (companyId == null || !containsIgnoreCase(companyIds, companyId)) {
                return false;
            }
        }
        if (categoryCodes != null && !categoryCodes.isEmpty()) {
            if (categoryCode == null || !containsIgnoreCase(categoryCodes, categoryCode)) {
                return false;
            }
        }
        if (severities != null && !severities.isEmpty()) {
            if (severity == null || !containsIgnoreCase(severities, severity)) {
                return false;
            }
        }
        if (priorities != null && !priorities.isEmpty()) {
            if (priority == null || !containsIgnoreCase(priorities, priority)) {
                return false;
            }
        }
        if (channels != null && !channels.isEmpty()) {
            if (channel == null || !containsIgnoreCase(channels, channel)) {
                return false;
            }
        }
        return true;
    }

    private boolean containsIgnoreCase(List<String> list, String target) {
        if (list == null || target == null) return false;
        return list.stream().anyMatch(item -> item.equalsIgnoreCase(target));
    }
}

