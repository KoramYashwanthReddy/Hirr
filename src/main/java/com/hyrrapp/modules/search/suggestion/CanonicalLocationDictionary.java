package com.hyrrapp.modules.search.suggestion;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Standardized canonical locations dictionary with hierarchy (HUSP Module 76).
 */
@Component
public class CanonicalLocationDictionary {

    public record CanonicalLocation(
            String id,
            String city,
            String state,
            String country,
            boolean isRemote,
            String formattedDisplay
    ) {}

    private final List<CanonicalLocation> locations = new ArrayList<>();
    private final Map<String, CanonicalLocation> lookupMap = new LinkedHashMap<>();

    public CanonicalLocationDictionary() {
        initDictionary();
    }

    private void addLocation(String city, String state, String country, boolean isRemote) {
        String formatted = isRemote ? city : (state != null && !state.isEmpty() ? city + ", " + state + ", " + country : city + ", " + country);
        String id = "loc_" + formatted.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
        CanonicalLocation loc = new CanonicalLocation(id, city, state, country, isRemote, formatted);
        locations.add(loc);
        lookupMap.put(city.toLowerCase(Locale.ROOT), loc);
        lookupMap.put(formatted.toLowerCase(Locale.ROOT), loc);
    }

    private void initDictionary() {
        // Remote options
        addLocation("Remote", "", "Worldwide", true);
        addLocation("Remote - India", "", "India", true);
        addLocation("Remote - US", "", "United States", true);
        addLocation("Remote - Europe", "", "Europe", true);

        // India Tech Hubs
        addLocation("Bengaluru", "Karnataka", "India", false);
        addLocation("Hyderabad", "Telangana", "India", false);
        addLocation("Pune", "Maharashtra", "India", false);
        addLocation("Mumbai", "Maharashtra", "India", false);
        addLocation("Gurgaon", "Haryana", "India", false);
        addLocation("Noida", "Uttar Pradesh", "India", false);
        addLocation("Delhi NCR", "Delhi", "India", false);
        addLocation("Chennai", "Tamil Nadu", "India", false);
        addLocation("Kolkata", "West Bengal", "India", false);
        addLocation("Ahmedabad", "Gujarat", "India", false);
        addLocation("Kochi", "Kerala", "India", false);

        // United States Hubs
        addLocation("San Francisco", "California", "United States", false);
        addLocation("San Jose", "California", "United States", false);
        addLocation("New York", "New York", "United States", false);
        addLocation("Seattle", "Washington", "United States", false);
        addLocation("Austin", "Texas", "United States", false);
        addLocation("Boston", "Massachusetts", "United States", false);
        addLocation("Chicago", "Illinois", "United States", false);
        addLocation("Los Angeles", "California", "United States", false);

        // Global Tech Hubs
        addLocation("London", "", "United Kingdom", false);
        addLocation("Berlin", "", "Germany", false);
        addLocation("Amsterdam", "", "Netherlands", false);
        addLocation("Toronto", "Ontario", "Canada", false);
        addLocation("Vancouver", "British Columbia", "Canada", false);
        addLocation("Singapore", "", "Singapore", false);
        addLocation("Dubai", "", "United Arab Emirates", false);
        addLocation("Sydney", "New South Wales", "Australia", false);
    }

    public List<CanonicalLocation> getAllLocations() {
        return Collections.unmodifiableList(locations);
    }

    public List<CanonicalLocation> findMatches(String prefix, int limit) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return locations.stream().limit(limit).toList();
        }
        String clean = prefix.trim().toLowerCase(Locale.ROOT);
        Map<String, CanonicalLocation> results = new LinkedHashMap<>();

        // 1. Exact match on city or formatted
        CanonicalLocation exact = lookupMap.get(clean);
        if (exact != null) {
            results.put(exact.formattedDisplay(), exact);
        }

        // 2. Prefix match on city
        for (CanonicalLocation loc : locations) {
            if (loc.city().toLowerCase(Locale.ROOT).startsWith(clean) && !results.containsKey(loc.formattedDisplay())) {
                results.put(loc.formattedDisplay(), loc);
                if (results.size() >= limit) break;
            }
        }

        // 3. Substring match on formatted
        if (results.size() < limit && clean.length() >= 3) {
            for (CanonicalLocation loc : locations) {
                if (loc.formattedDisplay().toLowerCase(Locale.ROOT).contains(clean) && !results.containsKey(loc.formattedDisplay())) {
                    results.put(loc.formattedDisplay(), loc);
                    if (results.size() >= limit) break;
                }
            }
        }

        return new ArrayList<>(results.values());
    }

    public Optional<CanonicalLocation> findByCityOrFormatted(String text) {
        if (text == null) return Optional.empty();
        return Optional.ofNullable(lookupMap.get(text.trim().toLowerCase(Locale.ROOT)));
    }
}

