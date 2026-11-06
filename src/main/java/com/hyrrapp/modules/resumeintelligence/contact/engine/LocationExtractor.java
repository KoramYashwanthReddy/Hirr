package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic geographic location parser for resume contact blocks.
 * Zero external geocoding calls (strictly rule-based).
 */
@Component
public class LocationExtractor {

    private static final Set<String> US_STATES = Set.of(
            "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "FL", "GA",
            "HI", "ID", "IL", "IN", "IA", "KS", "KY", "LA", "ME", "MD",
            "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ",
            "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC",
            "SD", "TN", "TX", "UT", "VT", "VA", "WA", "WV", "WI", "WY", "DC"
    );

    private static final Map<String, String> COMMON_COUNTRIES = Map.ofEntries(
            Map.entry("usa", "United States"),
            Map.entry("us", "United States"),
            Map.entry("united states", "United States"),
            Map.entry("united states of america", "United States"),
            Map.entry("uk", "United Kingdom"),
            Map.entry("united kingdom", "United Kingdom"),
            Map.entry("great britain", "United Kingdom"),
            Map.entry("india", "India"),
            Map.entry("canada", "Canada"),
            Map.entry("australia", "Australia"),
            Map.entry("germany", "Germany"),
            Map.entry("france", "France"),
            Map.entry("japan", "Japan"),
            Map.entry("singapore", "Singapore"),
            Map.entry("netherlands", "Netherlands"),
            Map.entry("ireland", "Ireland"),
            Map.entry("spain", "Spain"),
            Map.entry("italy", "Italy"),
            Map.entry("switzerland", "Switzerland"),
            Map.entry("sweden", "Sweden"),
            Map.entry("uae", "United Arab Emirates"),
            Map.entry("united arab emirates", "United Arab Emirates"),
            Map.entry("brazil", "Brazil"),
            Map.entry("mexico", "Mexico")
    );

    private static final Pattern US_ZIP_PATTERN = Pattern.compile("\\b(\\d{5}(?:-\\d{4})?)\\b");
    private static final Pattern INDIAN_PIN_PATTERN = Pattern.compile("\\b(\\d{6})\\b");
    private static final Pattern CANADIAN_POSTAL_PATTERN = Pattern.compile("\\b([A-Za-z]\\d[A-Za-z][ -]?\\d[A-Za-z]\\d)\\b");

    public static class LocationExtractionResult {
        private final String city;
        private final String stateOrRegion;
        private final String country;
        private final String postalCode;
        private final String formattedLocation;
        private final List<ExtractedContactField> evidence;

        public LocationExtractionResult(String city, String stateOrRegion, String country,
                                        String postalCode, String formattedLocation, List<ExtractedContactField> evidence) {
            this.city = city;
            this.stateOrRegion = stateOrRegion;
            this.country = country;
            this.postalCode = postalCode;
            this.formattedLocation = formattedLocation;
            this.evidence = evidence != null ? evidence : new ArrayList<>();
        }

        public String getCity() { return city; }
        public String getStateOrRegion() { return stateOrRegion; }
        public String getCountry() { return country; }
        public String getPostalCode() { return postalCode; }
        public String getFormattedLocation() { return formattedLocation; }
        public List<ExtractedContactField> getEvidence() { return evidence; }
    }

    public LocationExtractionResult extractLocation(String text, String sourceSection, int lineOffset) {
        if (text == null || text.isBlank()) {
            return new LocationExtractionResult(null, null, null, null, null, Collections.emptyList());
        }

        List<ExtractedContactField> evidence = new ArrayList<>();
        String[] lines = text.split("\r?\n");

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int currentLineNumber = lineOffset + i + 1;

            // Tokens separated by pipe or bullet
            String[] tokens = line.split("[|•\t]");
            for (String token : tokens) {
                String candidate = token.trim();
                if (candidate.isEmpty() || candidate.contains("@") || candidate.contains("http") || candidate.contains("github.com") || candidate.contains("linkedin.com")) {
                    continue;
                }

                LocationExtractionResult res = parseLocationCandidate(candidate, sourceSection, currentLineNumber);
                if (res != null && (res.city != null || res.country != null || res.stateOrRegion != null)) {
                    return res;
                }
            }
        }

        return new LocationExtractionResult(null, null, null, null, null, Collections.emptyList());
    }

    private LocationExtractionResult parseLocationCandidate(String candidate, String sourceSection, int lineNumber) {
        String clean = candidate.replaceAll("^[^\\p{L}0-9]+", "").replaceAll("[^\\p{L}0-9]+$", "").trim();
        if (clean.length() < 3 || clean.length() > 80) return null;

        List<ExtractedContactField> evidence = new ArrayList<>();

        // Extract postal code if present
        String postalCode = null;
        Matcher zipMatcher = US_ZIP_PATTERN.matcher(clean);
        if (zipMatcher.find()) {
            postalCode = zipMatcher.group(1);
        } else {
            Matcher caMatcher = CANADIAN_POSTAL_PATTERN.matcher(clean);
            if (caMatcher.find()) {
                postalCode = caMatcher.group(1);
            } else {
                Matcher inMatcher = INDIAN_PIN_PATTERN.matcher(clean);
                if (inMatcher.find()) {
                    postalCode = inMatcher.group(1);
                }
            }
        }

        // Split by comma
        String[] parts = clean.split(",");
        String city = null;
        String state = null;
        String country = null;
        boolean explicitCountry = false;

        if (parts.length >= 2) {
            city = parts[0].trim();

            if (parts.length == 2) {
                // E.g. "San Francisco, CA" or "Austin, TX 78701" or "London, UK" or "Bengaluru, India"
                String second = parts[1].trim();
                String secondWithoutZip = postalCode != null ? second.replace(postalCode, "").trim() : second;

                String upperSecond = secondWithoutZip.toUpperCase(Locale.ROOT);
                if (US_STATES.contains(upperSecond)) {
                    state = upperSecond;
                    country = "United States";
                    explicitCountry = false; // Inferred from US state code
                } else if (COMMON_COUNTRIES.containsKey(secondWithoutZip.toLowerCase(Locale.ROOT))) {
                    country = COMMON_COUNTRIES.get(secondWithoutZip.toLowerCase(Locale.ROOT));
                    explicitCountry = true;
                } else {
                    state = secondWithoutZip;
                }
            } else if (parts.length >= 3) {
                // E.g. "San Jose, CA, USA" or "Pune, Maharashtra, India"
                state = parts[1].trim();
                if (postalCode != null) {
                    state = state.replace(postalCode, "").trim();
                }
                String upperState = state.toUpperCase(Locale.ROOT);
                if (US_STATES.contains(upperState)) {
                    state = upperState;
                }

                String third = parts[2].trim();
                if (postalCode != null) {
                    third = third.replace(postalCode, "").trim();
                }
                if (COMMON_COUNTRIES.containsKey(third.toLowerCase(Locale.ROOT))) {
                    country = COMMON_COUNTRIES.get(third.toLowerCase(Locale.ROOT));
                    explicitCountry = true;
                } else {
                    country = third;
                    explicitCountry = true;
                }
            }
        } else {
            // Single token, e.g. "San Francisco" or "London" or "United States"
            String lower = clean.toLowerCase(Locale.ROOT);
            if (COMMON_COUNTRIES.containsKey(lower)) {
                country = COMMON_COUNTRIES.get(lower);
                explicitCountry = true;
            }
        }

        if (city != null || state != null || country != null) {
            String formatted = formatLocationString(city, state, explicitCountry ? country : null, postalCode);

            if (city != null) {
                evidence.add(buildEvidence(ContactFieldType.CITY, city, city, sourceSection, lineNumber, "LOCATION_CITY_RULE"));
            }
            if (state != null) {
                evidence.add(buildEvidence(ContactFieldType.STATE, state, state, sourceSection, lineNumber, "LOCATION_STATE_RULE"));
            }
            if (country != null) {
                evidence.add(buildEvidence(ContactFieldType.COUNTRY, country, country, sourceSection, lineNumber, "LOCATION_COUNTRY_RULE"));
            }
            if (postalCode != null) {
                evidence.add(buildEvidence(ContactFieldType.POSTAL_CODE, postalCode, postalCode, sourceSection, lineNumber, "LOCATION_POSTAL_CODE_RULE"));
            }

            return new LocationExtractionResult(city, state, country, postalCode, formatted, evidence);
        }

        return new LocationExtractionResult(null, null, null, null, null, evidence);
    }

    private String formatLocationString(String city, String state, String country, String zip) {
        StringBuilder sb = new StringBuilder();
        if (city != null && !city.isBlank()) sb.append(city);
        if (state != null && !state.isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(state);
        }
        if (zip != null && !zip.isBlank()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(zip);
        }
        if (country != null && !country.isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(country);
        }
        return sb.toString();
    }

    private ExtractedContactField buildEvidence(ContactFieldType type, String raw, String normalized,
                                                String section, int line, String ruleId) {
        return ExtractedContactField.builder()
                .fieldType(type)
                .rawValue(raw)
                .normalizedValue(normalized)
                .status(ContactFieldStatus.EXTRACTED)
                .sourceSection(section)
                .startLine(line)
                .endLine(line)
                .ruleId(ruleId)
                .confidenceReason("Deterministic rule match against geographic lexicon")
                .isAmbiguous(false)
                .requiresConfirmation(false)
                .build();
    }
}
