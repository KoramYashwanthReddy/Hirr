package com.hyrrapp.modules.resumeintelligence.experience.engine;

import com.hyrrapp.modules.resumeintelligence.experience.enums.EmploymentType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.LocationType;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministically extracts work arrangement (Remote/Hybrid/On-site),
 * employment contract type (Full-time/Contract/Internship), and associated location.
 */
@Component
public class EmploymentMetadataExtractor {

    private static final Set<String> US_STATES = Set.of(
            "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "FL", "GA",
            "HI", "ID", "IL", "IN", "IA", "KS", "KY", "LA", "ME", "MD",
            "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ",
            "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC",
            "SD", "TN", "TX", "UT", "VT", "VA", "WA", "WV", "WI", "WY", "DC"
    );

    private static final Pattern CITY_STATE_PATTERN = Pattern.compile(
            "\\b([A-Za-z\\s.]+),\\s*([A-Za-z]{2}|[A-Za-z\\s]+)\\b"
    );

    public static class MetadataExtractionResult {
        private final LocationType locationType;
        private final EmploymentType employmentType;
        private final String location;

        public MetadataExtractionResult(LocationType locationType, EmploymentType employmentType, String location) {
            this.locationType = locationType;
            this.employmentType = employmentType;
            this.location = location;
        }

        public LocationType getLocationType() { return locationType; }
        public EmploymentType getEmploymentType() { return employmentType; }
        public String getLocation() { return location; }
    }

    public MetadataExtractionResult extractMetadata(String line) {
        if (line == null || line.isBlank()) {
            return new MetadataExtractionResult(LocationType.UNSPECIFIED, EmploymentType.UNSPECIFIED, null);
        }

        String lower = line.toLowerCase(Locale.ROOT);

        // 1. Location Type
        LocationType locationType = LocationType.UNSPECIFIED;
        if (lower.contains("remote")) {
            locationType = LocationType.REMOTE;
        } else if (lower.contains("hybrid")) {
            locationType = LocationType.HYBRID;
        } else if (lower.contains("on-site") || lower.contains("onsite")) {
            locationType = LocationType.ON_SITE;
        }

        // 2. Employment Type
        EmploymentType employmentType = EmploymentType.UNSPECIFIED;
        if (lower.contains("full-time") || lower.contains("full time") || lower.contains("permanent")) {
            employmentType = EmploymentType.FULL_TIME;
        } else if (lower.contains("part-time") || lower.contains("part time")) {
            employmentType = EmploymentType.PART_TIME;
        } else if (lower.contains("contract") || lower.contains("contractor") || lower.contains("freelance")) {
            employmentType = EmploymentType.CONTRACT;
        } else if (lower.contains("intern") || lower.contains("internship") || lower.contains("co-op")) {
            employmentType = EmploymentType.INTERNSHIP;
        } else if (lower.contains("temporary") || lower.contains("temp")) {
            employmentType = EmploymentType.TEMPORARY;
        }

        // 3. Location String (City, State / Country)
        String location = null;
        if (line.contains("|") || line.contains("•") || line.contains(",")) {
            location = parseLocation(line);
        }

        return new MetadataExtractionResult(locationType, employmentType, location);
    }

    private String parseLocation(String line) {
        String[] tokens = line.split("[|•]");
        for (String token : tokens) {
            String candidate = token.trim();
            // Check for "City, State" (e.g. "San Francisco, CA" or "Austin, TX")
            Matcher m = CITY_STATE_PATTERN.matcher(candidate);
            if (m.find()) {
                String city = m.group(1).trim();
                String state = m.group(2).trim();
                if (US_STATES.contains(state.toUpperCase(Locale.ROOT)) || state.length() > 2) {
                    // Filter out dates or titles that happen to have a comma
                    if (!city.matches(".*\\d.*") && !state.matches(".*\\d.*") && city.length() >= 3) {
                        return city + ", " + state;
                    }
                }
            }
        }
        return null;
    }
}

