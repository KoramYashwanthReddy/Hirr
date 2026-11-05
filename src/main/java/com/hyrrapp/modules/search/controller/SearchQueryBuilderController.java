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
 * Controller for Query Builder Metadata, Expression Validation, Boolean Compilation, and Direct Execution.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/query-builder")
@RequiredArgsConstructor
public class SearchQueryBuilderController {

    private final CandidateSearchService searchService;

    @GetMapping("/fields")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getFields(
            @RequestParam(required = false, defaultValue = "JOB", name = "domain") String domain,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        String dom = (domain != null && !domain.isBlank()) ? domain.toUpperCase(Locale.ROOT) : "JOB";
        List<Map<String, Object>> fields = new ArrayList<>();

        if ("CANDIDATE".equals(dom) || "CANDIDATES".equals(dom)) {
            fields.add(createField("skills", "Required / Recorded Skills", "CANDIDATE", "MULTI_VALUE",
                    List.of("CONTAINS_ALL", "CONTAINS_ANY", "CONTAINS", "EQUALS", "EXCLUDES"),
                    List.of("Java", "React", "Python", "Docker", "Kubernetes")));
            fields.add(createField("headline", "Professional Headline", "CANDIDATE", "TEXT",
                    List.of("CONTAINS", "EQUALS", "STARTS_WITH", "EXACT_PHRASE"),
                    List.of("Senior Backend Engineer", "Full Stack Developer", "Tech Lead")));
            fields.add(createField("location", "Location", "CANDIDATE", "LOCATION",
                    List.of("EQUALS", "CONTAINS", "WITHIN"),
                    List.of("Bengaluru", "Hyderabad", "Remote")));
            fields.add(createField("experience", "Total Experience (Years)", "CANDIDATE", "NUMBER",
                    List.of("GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL", "EQUALS", "BETWEEN"),
                    List.of("3", "5", "8")));
            fields.add(createField("currentCompany", "Current Company", "CANDIDATE", "TEXT",
                    List.of("CONTAINS", "EQUALS"),
                    List.of("Google", "Microsoft", "Amazon", "BHU Cloud Labs")));
        } else if ("COMPANY".equals(dom) || "COMPANIES".equals(dom)) {
            fields.add(createField("name", "Company Name", "COMPANY", "TEXT",
                    List.of("CONTAINS", "EQUALS", "STARTS_WITH", "EXACT_PHRASE"),
                    List.of("BHU Systems", "Acme Corp", "Tech Solutions")));
            fields.add(createField("industry", "Industry Sector", "COMPANY", "TEXT",
                    List.of("CONTAINS", "EQUALS"),
                    List.of("Software & IT", "Financial Services", "Healthcare")));
            fields.add(createField("location", "Headquarters Location", "COMPANY", "LOCATION",
                    List.of("EQUALS", "CONTAINS"),
                    List.of("Bengaluru", "San Francisco", "London")));
            fields.add(createField("size", "Company Size (Employees)", "COMPANY", "NUMBER",
                    List.of("GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL", "BETWEEN"),
                    List.of("50", "250", "1000")));
        } else {
            // Default to JOB domain
            fields.add(createField("skills", "Required Skills", "JOB", "MULTI_VALUE",
                    List.of("CONTAINS_ALL", "CONTAINS_ANY", "CONTAINS", "EQUALS", "EXCLUDES"),
                    List.of("Java", "Spring Boot", "PostgreSQL", "Docker", "AWS")));
            fields.add(createField("title", "Job Title", "JOB", "TEXT",
                    List.of("CONTAINS", "EQUALS", "STARTS_WITH", "EXACT_PHRASE"),
                    List.of("Senior Backend Engineer", "Distributed Systems Specialist", "DevOps Engineer")));
            fields.add(createField("company", "Company Name", "JOB", "TEXT",
                    List.of("CONTAINS", "EQUALS"),
                    List.of("BHU Cloud Labs", "Bhuvan Dynamics", "Acme Corp")));
            fields.add(createField("location", "Job Location", "JOB", "LOCATION",
                    List.of("EQUALS", "CONTAINS", "WITHIN"),
                    List.of("Bengaluru", "Hyderabad", "Remote", "Pune")));
            fields.add(createField("workmode", "Work Mode", "JOB", "TEXT",
                    List.of("EQUALS", "CONTAINS"),
                    List.of("Remote", "Hybrid", "On-site")));
            fields.add(createField("department", "Department", "JOB", "TEXT",
                    List.of("CONTAINS", "EQUALS"),
                    List.of("Engineering", "Product", "Cloud Infrastructure")));
            fields.add(createField("experience", "Experience Required (Years)", "JOB", "NUMBER",
                    List.of("GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL", "EQUALS", "BETWEEN"),
                    List.of("2", "4", "6", "8")));
            fields.add(createField("easyApply", "Easy Apply Available", "JOB", "BOOLEAN",
                    List.of("IS_TRUE", "IS_FALSE"),
                    List.of("true", "false")));
        }

        return ResponseEntity.ok(ApiResponse.success("Searchable fields retrieved successfully", fields));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validate(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Object> preview = compilePreview(request);
        return ResponseEntity.ok(ApiResponse.success("Structured query is valid", preview));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> preview(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Object> preview = compilePreview(request);
        return ResponseEntity.ok(ApiResponse.success("Query preview generated successfully", preview));
    }

    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<CandidateSearchResponse>> execute(
            @RequestBody(required = false) Map<String, Object> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Object> preview = compilePreview(request);
        String compiled = (String) preview.getOrDefault("compiledBooleanQuery", "");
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

        return ResponseEntity.ok(ApiResponse.success("Structured query executed successfully", response));
    }

    private Map<String, Object> compilePreview(Map<String, Object> request) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (request == null) {
            result.put("humanReadable", "(No conditions configured)");
            result.put("compiledBooleanQuery", "*");
            result.put("domain", "JOB");
            result.put("valid", true);
            result.put("validationMessages", List.of());
            return result;
        }

        String domain = request.get("domain") != null ? String.valueOf(request.get("domain")) : "JOB";
        result.put("domain", domain);

        Object rootGroupObj = request.get("rootGroup");
        List<Map<String, Object>> conditions = new ArrayList<>();
        String combinator = "AND";
        boolean negated = false;

        if (rootGroupObj instanceof Map<?, ?> rootGroup) {
            if (rootGroup.get("combinator") != null) combinator = String.valueOf(rootGroup.get("combinator"));
            if (Boolean.TRUE.equals(rootGroup.get("negated"))) negated = true;
            Object conds = rootGroup.get("conditions");
            if (conds instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> casted = (Map<String, Object>) m;
                        conditions.add(casted);
                    }
                }
            }
        }

        if (conditions.isEmpty()) {
            result.put("humanReadable", "(No conditions configured)");
            result.put("compiledBooleanQuery", "*");
            result.put("valid", true);
            result.put("validationMessages", List.of());
            return result;
        }

        List<String> humanParts = new ArrayList<>();
        List<String> boolParts = new ArrayList<>();

        for (Map<String, Object> cond : conditions) {
            String field = cond.get("field") != null ? String.valueOf(cond.get("field")) : "keyword";
            String op = cond.get("operator") != null ? String.valueOf(cond.get("operator")) : "CONTAINS";
            String val = cond.get("value") != null ? String.valueOf(cond.get("value")) : "";
            String secVal = cond.get("secondaryValue") != null ? String.valueOf(cond.get("secondaryValue")) : "";
            boolean isNeg = Boolean.TRUE.equals(cond.get("negated"));

            if (val.isBlank() && !op.startsWith("IS_")) {
                continue;
            }

            String humanCond = (isNeg ? "NOT " : "") + field + " " + op + (secVal.isBlank() ? " \"" + val + "\"" : " [" + val + " TO " + secVal + "]");
            humanParts.add(humanCond);

            String boolCond = compileConditionToBoolean(field, op, val, secVal, isNeg);
            boolParts.add(boolCond);
        }

        if (humanParts.isEmpty()) {
            result.put("humanReadable", "(No active conditions)");
            result.put("compiledBooleanQuery", "*");
        } else {
            String delimiter = " " + combinator + " ";
            String humanCombined = "(" + String.join(delimiter, humanParts) + ")";
            if (negated) humanCombined = "NOT " + humanCombined;
            result.put("humanReadable", humanCombined);

            String boolCombined = "(" + String.join(delimiter, boolParts) + ")";
            if (negated) boolCombined = "NOT " + boolCombined;
            result.put("compiledBooleanQuery", boolCombined);
        }

        result.put("valid", true);
        result.put("validationMessages", List.of());
        return result;
    }

    private String compileConditionToBoolean(String field, String operator, String value, String secVal, boolean negated) {
        String base;
        switch (operator) {
            case "EQUALS", "EXACT_PHRASE" -> base = field + ":\"" + value + "\"";
            case "STARTS_WITH" -> base = field + ":" + value + "*";
            case "GREATER_THAN_OR_EQUAL" -> base = field + ":[" + value + " TO *]";
            case "LESS_THAN_OR_EQUAL" -> base = field + ":[* TO " + value + "]";
            case "BETWEEN" -> base = field + ":[" + value + " TO " + (!secVal.isBlank() ? secVal : "*") + "]";
            case "IS_TRUE" -> base = field + ":true";
            case "IS_FALSE" -> base = field + ":false";
            case "EXCLUDES" -> {
                return "NOT " + field + ":\"" + value + "\"";
            }
            default -> base = field + ":" + value;
        }
        return negated ? "NOT " + base : base;
    }

    private Map<String, Object> createField(String field, String displayName, String domain,
                                            String fieldType, List<String> allowedOps, List<String> examples) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("field", field);
        map.put("displayName", displayName);
        map.put("domain", domain);
        map.put("fieldType", fieldType);
        map.put("allowedOperators", allowedOps);
        map.put("requiresRecruiterOrAdmin", false);
        map.put("exampleValues", examples);
        return map;
    }
}

