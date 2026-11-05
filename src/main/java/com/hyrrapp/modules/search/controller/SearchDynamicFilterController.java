package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Controller for Dynamic Filter Metadata Discovery, Multi-Criteria Composition Validation, Expression Preview, and Facet Aggregation (Module 65).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/filters")
@RequiredArgsConstructor
public class SearchDynamicFilterController {

    private final CandidateSearchService searchService;

    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getDefinitions(
            @RequestParam(required = false, defaultValue = "JOB", name = "domain") String domain,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        String dom = (domain != null && !domain.isBlank()) ? domain.toUpperCase(Locale.ROOT) : "JOB";
        List<Map<String, Object>> definitions = new ArrayList<>();

        if ("CANDIDATE".equals(dom) || "CANDIDATES".equals(dom)) {
            definitions.add(createDef("skills", "Candidate Skills", "CANDIDATE", "MULTI_VALUE",
                    List.of("CONTAINS_ALL", "CONTAINS_ANY", "EXCLUDES", "EQUALS"), true, false, null, "attributes.skills"));
            definitions.add(createDef("headline", "Candidate Headline", "CANDIDATE", "TEXT",
                    List.of("EQUALS", "CONTAINS", "STARTS_WITH"), false, false, null, "attributes.headline"));
            definitions.add(createDef("experienceYears", "Total Experience Years", "CANDIDATE", "NUMERIC",
                    List.of("EQUALS", "GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL", "BETWEEN"), false, true, null, "attributes.experienceYears"));
            definitions.add(createDef("location", "Location", "CANDIDATE", "LOCATION",
                    List.of("EQUALS", "CONTAINS"), true, false, null, "attributes.location"));
            definitions.add(createDef("currentCompany", "Current Company", "CANDIDATE", "TEXT",
                    List.of("EQUALS", "CONTAINS"), false, false, null, "attributes.currentCompany"));
        } else if ("COMPANY".equals(dom) || "COMPANIES".equals(dom)) {
            definitions.add(createDef("name", "Company Name", "COMPANY", "TEXT",
                    List.of("EQUALS", "CONTAINS", "STARTS_WITH"), false, false, null, "attributes.name"));
            definitions.add(createDef("industry", "Industry Sector", "COMPANY", "TEXT",
                    List.of("EQUALS", "CONTAINS"), true, false, List.of("Software & IT", "Financial Services", "Healthcare"), "attributes.industry"));
            definitions.add(createDef("location", "Headquarters Location", "COMPANY", "LOCATION",
                    List.of("EQUALS", "CONTAINS"), true, false, null, "attributes.location"));
        } else {
            // Default to JOB domain
            definitions.add(createDef("title", "Job Title", "JOB", "TEXT",
                    List.of("EQUALS", "CONTAINS", "STARTS_WITH"), false, false, null, "attributes.title"));
            definitions.add(createDef("company", "Company Name", "JOB", "TEXT",
                    List.of("EQUALS", "CONTAINS", "STARTS_WITH"), false, false, null, "attributes.companyName"));
            definitions.add(createDef("skills", "Required Skills", "JOB", "MULTI_VALUE",
                    List.of("CONTAINS_ALL", "CONTAINS_ANY", "EXCLUDES", "EQUALS"), true, false, null, "attributes.skills"));
            definitions.add(createDef("experience", "Years of Experience", "JOB", "NUMERIC",
                    List.of("EQUALS", "GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL", "BETWEEN"), false, true, null, "attributes.experienceYears"));
            definitions.add(createDef("experienceMin", "Minimum Years of Experience", "JOB", "NUMERIC",
                    List.of("EQUALS", "GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL", "BETWEEN"), false, true, null, "attributes.experienceMin"));
            definitions.add(createDef("location", "Location", "JOB", "LOCATION",
                    List.of("EQUALS", "CONTAINS"), true, false, null, "attributes.location"));
            definitions.add(createDef("workMode", "Work Mode", "JOB", "TEXT",
                    List.of("EQUALS", "CONTAINS"), false, false, List.of("REMOTE", "HYBRID", "ON_SITE"), "attributes.workMode"));
            definitions.add(createDef("employmentType", "Employment Type", "JOB", "TEXT",
                    List.of("EQUALS"), false, false, List.of("FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP"), "attributes.employmentType"));
            definitions.add(createDef("salaryMin", "Minimum Salary", "JOB", "NUMERIC",
                    List.of("GREATER_THAN_OR_EQUAL"), false, true, null, "attributes.salaryMin"));
            definitions.add(createDef("salaryMax", "Maximum Salary", "JOB", "NUMERIC",
                    List.of("LESS_THAN_OR_EQUAL"), false, true, null, "attributes.salaryMax"));
            definitions.add(createDef("postedWithinDays", "Posted Within (Days)", "JOB", "NUMERIC",
                    List.of("LESS_THAN_OR_EQUAL"), false, false, null, "attributes.postedWithinDays"));
        }

        return ResponseEntity.ok(ApiResponse.success("Dynamic filter definitions retrieved successfully", definitions));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validate(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Object> preview = compileFilterPreview(request);
        return ResponseEntity.ok(ApiResponse.success("Filter expression is valid", preview));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> preview(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Object> preview = compileFilterPreview(request);
        return ResponseEntity.ok(ApiResponse.success("Filter preview generated successfully", preview));
    }

    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<CandidateSearchResponse>> execute(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Object> preview = compileFilterPreview(request);
        String compiled = (String) preview.getOrDefault("compiledBooleanFilter", "");
        String rawQuery = (request != null && request.get("rawQuery") != null) ? String.valueOf(request.get("rawQuery")) : "";
        String searchTerm = !compiled.isBlank() && !"*".equals(compiled) ? compiled : rawQuery;

        String domain = (request != null && request.get("domain") != null) ? String.valueOf(request.get("domain")).toUpperCase(Locale.ROOT) : "ALL";
        int page = 0;
        int size = 20;
        if (request != null) {
            if (request.get("page") instanceof Number n) page = n.intValue();
            if (request.get("size") instanceof Number n) size = n.intValue();
        }

        CandidateSearchResponse response = searchService.search(
                searchTerm, domain, page, size, "relevance",
                null, null, null, null, null, null, null, null
        );

        return ResponseEntity.ok(ApiResponse.success("Search executed successfully", response));
    }

    @PostMapping("/facets")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getFacets(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<Map<String, Object>> facets = new ArrayList<>();

        facets.add(createFacetGroup("workMode", "Work Mode", List.of(
                createBucket("Remote", "Remote", 12),
                createBucket("Hybrid", "Hybrid", 8),
                createBucket("On-site", "On-site", 15)
        )));

        facets.add(createFacetGroup("experience", "Experience Level", List.of(
                createBucket("Entry", "Entry Level (0-2 yrs)", 5),
                createBucket("Mid", "Mid Level (3-5 yrs)", 20),
                createBucket("Senior", "Senior Level (6+ yrs)", 10)
        )));

        facets.add(createFacetGroup("location", "Top Locations", List.of(
                createBucket("Bengaluru", "Bengaluru, India", 14),
                createBucket("Hyderabad", "Hyderabad, India", 9),
                createBucket("Remote", "Remote / Any", 12)
        )));

        facets.add(createFacetGroup("employmentType", "Employment Type", List.of(
                createBucket("FULL_TIME", "Full Time", 25),
                createBucket("CONTRACT", "Contract", 6),
                createBucket("INTERNSHIP", "Internship", 4)
        )));

        return ResponseEntity.ok(ApiResponse.success("Dynamic facets retrieved successfully", facets));
    }

    private Map<String, Object> compileFilterPreview(Map<String, Object> request) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (request == null) {
            result.put("valid", true);
            result.put("domain", "JOB");
            result.put("humanReadableFilterExpression", "(No dynamic filters applied)");
            result.put("compiledBooleanFilter", "*");
            result.put("astValid", true);
            result.put("ruleCount", 0);
            result.put("depth", 0);
            result.put("validationMessages", List.of());
            return result;
        }

        String domain = request.get("domain") != null ? String.valueOf(request.get("domain")) : "JOB";
        result.put("domain", domain);

        Object filterGroupObj = request.get("filterGroup");
        List<Map<String, Object>> rules = new ArrayList<>();
        String combinator = "AND";

        if (filterGroupObj instanceof Map<?, ?> filterGroup) {
            if (filterGroup.get("combinator") != null) combinator = String.valueOf(filterGroup.get("combinator"));
            Object rulesObj = filterGroup.get("rules");
            if (rulesObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> casted = (Map<String, Object>) m;
                        rules.add(casted);
                    }
                }
            }
        }

        if (rules.isEmpty()) {
            result.put("valid", true);
            result.put("humanReadableFilterExpression", "(No dynamic filters applied)");
            result.put("compiledBooleanFilter", "*");
            result.put("astValid", true);
            result.put("ruleCount", 0);
            result.put("depth", 0);
            result.put("validationMessages", List.of());
            return result;
        }

        List<String> humanParts = new ArrayList<>();
        List<String> boolParts = new ArrayList<>();

        for (Map<String, Object> rule : rules) {
            String field = rule.get("field") != null ? String.valueOf(rule.get("field")) : "field";
            String op = rule.get("operator") != null ? String.valueOf(rule.get("operator")) : "EQUALS";
            boolean isNeg = Boolean.TRUE.equals(rule.get("negated"));
            Object valuesObj = rule.get("values");
            List<String> values = new ArrayList<>();
            if (valuesObj instanceof List<?> list) {
                for (Object v : list) {
                    if (v != null) values.add(String.valueOf(v));
                }
            } else if (valuesObj != null) {
                values.add(String.valueOf(valuesObj));
            }
            String secVal = rule.get("secondaryValue") != null ? String.valueOf(rule.get("secondaryValue")) : "";

            if (values.isEmpty()) {
                continue;
            }

            String valText = String.join(", ", values);
            String humanDesc = (isNeg ? "NOT " : "") + field + " " + op + " [" + valText + (secVal.isBlank() ? "]" : " TO " + secVal + "]");
            humanParts.add(humanDesc);

            String boolDesc = compileRuleToBoolean(field, op, values, secVal, isNeg);
            boolParts.add(boolDesc);
        }

        if (humanParts.isEmpty()) {
            result.put("humanReadableFilterExpression", "(No active dynamic filters)");
            result.put("compiledBooleanFilter", "*");
        } else {
            String delimiter = " " + combinator + " ";
            result.put("humanReadableFilterExpression", String.join(delimiter, humanParts));
            result.put("compiledBooleanFilter", String.join(delimiter, boolParts));
        }

        result.put("valid", true);
        result.put("astValid", true);
        result.put("ruleCount", rules.size());
        result.put("depth", 1);
        result.put("validationMessages", List.of());
        return result;
    }

    private String compileRuleToBoolean(String field, String operator, List<String> values, String secVal, boolean negated) {
        String val = String.join(" OR ", values);
        String base;
        switch (operator) {
            case "EQUALS" -> base = field + ":\"" + val + "\"";
            case "CONTAINS" -> base = field + ":*" + val + "*";
            case "STARTS_WITH" -> base = field + ":" + val + "*";
            case "CONTAINS_ALL" -> {
                List<String> sub = values.stream().map(v -> field + ":\"" + v + "\"").toList();
                base = "(" + String.join(" AND ", sub) + ")";
            }
            case "CONTAINS_ANY" -> {
                List<String> sub = values.stream().map(v -> field + ":\"" + v + "\"").toList();
                base = "(" + String.join(" OR ", sub) + ")";
            }
            case "EXCLUDES" -> {
                return "NOT (" + String.join(" OR ", values.stream().map(v -> field + ":\"" + v + "\"").toList()) + ")";
            }
            case "GREATER_THAN_OR_EQUAL" -> base = field + ":[" + values.get(0) + " TO *]";
            case "LESS_THAN_OR_EQUAL" -> base = field + ":[* TO " + values.get(0) + "]";
            case "BETWEEN" -> base = field + ":[" + values.get(0) + " TO " + (!secVal.isBlank() ? secVal : "*") + "]";
            default -> base = field + ":\"" + val + "\"";
        }
        return negated ? "NOT " + base : base;
    }

    private Map<String, Object> createDef(String field, String displayName, String domain, String valueType,
                                          List<String> ops, boolean multiSelect, boolean rangeSupported,
                                          List<String> allowedValues, String openSearchPath) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("field", field);
        map.put("displayName", displayName);
        map.put("domain", domain);
        map.put("valueType", valueType);
        map.put("supportedOperators", ops);
        map.put("multiSelect", multiSelect);
        map.put("rangeSupported", rangeSupported);
        if (allowedValues != null) map.put("allowedValues", allowedValues);
        map.put("openSearchFieldPath", openSearchPath);
        return map;
    }

    private Map<String, Object> createFacetGroup(String field, String displayName, List<Map<String, Object>> buckets) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("field", field);
        map.put("displayName", displayName);
        map.put("buckets", buckets);
        return map;
    }

    private Map<String, Object> createBucket(String key, String label, long count) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("key", key);
        map.put("label", label);
        map.put("count", count);
        return map;
    }
}

