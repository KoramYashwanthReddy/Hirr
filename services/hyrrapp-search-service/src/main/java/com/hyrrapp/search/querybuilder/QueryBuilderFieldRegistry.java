package com.hyrrapp.search.querybuilder;

import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
public class QueryBuilderFieldRegistry {

    private final SearchAuthorizationService authorizationService;

    private final Map<String, List<SearchableFieldDescriptorDto>> domainFields = new HashMap<>();

    {
        initializeFields();
    }

    private void initializeFields() {
        // 1. JOB FIELDS
        List<SearchableFieldDescriptorDto> jobFields = new ArrayList<>();
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("skills")
                .displayName("Required Skills")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.MULTI_VALUE)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS_ALL, QueryBuilderOperator.CONTAINS_ANY, QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS, QueryBuilderOperator.EXCLUDES))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Java", "Spring Boot", "PostgreSQL", "Docker"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("title")
                .displayName("Job Title")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS, QueryBuilderOperator.STARTS_WITH, QueryBuilderOperator.EXACT_PHRASE))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Senior Backend Engineer", "Full Stack Developer"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("company")
                .displayName("Company Name")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("BHU Cloud Labs", "Acme Corp"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("location")
                .displayName("Location")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.LOCATION)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS, QueryBuilderOperator.WITHIN))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Bengaluru", "Hyderabad", "Remote"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("workmode")
                .displayName("Work Mode")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Remote", "Hybrid", "On-site"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("department")
                .displayName("Department")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Engineering", "Product", "Design"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("experience")
                .displayName("Experience Level / Years")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.NUMBER)
                .allowedOperators(List.of(QueryBuilderOperator.GREATER_THAN_OR_EQUAL, QueryBuilderOperator.LESS_THAN_OR_EQUAL, QueryBuilderOperator.EQUALS, QueryBuilderOperator.BETWEEN))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("3", "5", "8"))
                .build());
        jobFields.add(SearchableFieldDescriptorDto.builder()
                .field("easyApply")
                .displayName("Easy Apply")
                .domain("JOB")
                .fieldType(QueryBuilderFieldType.BOOLEAN)
                .allowedOperators(List.of(QueryBuilderOperator.IS_TRUE, QueryBuilderOperator.IS_FALSE))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("true", "false"))
                .build());
        domainFields.put("JOB", Collections.unmodifiableList(jobFields));

        // 2. CANDIDATE FIELDS (Role-restricted to recruiters and admins)
        List<SearchableFieldDescriptorDto> candidateFields = new ArrayList<>();
        candidateFields.add(SearchableFieldDescriptorDto.builder()
                .field("skills")
                .displayName("Skills & Technologies")
                .domain("CANDIDATE")
                .fieldType(QueryBuilderFieldType.MULTI_VALUE)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS_ALL, QueryBuilderOperator.CONTAINS_ANY, QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS, QueryBuilderOperator.EXCLUDES))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("Java", "Kotlin", "Go", "Kubernetes"))
                .build());
        candidateFields.add(SearchableFieldDescriptorDto.builder()
                .field("title")
                .displayName("Professional Title / Name")
                .domain("CANDIDATE")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS, QueryBuilderOperator.STARTS_WITH, QueryBuilderOperator.EXACT_PHRASE))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("Staff Engineer", "Koram Bhupal Reddy"))
                .build());
        candidateFields.add(SearchableFieldDescriptorDto.builder()
                .field("headline")
                .displayName("Headline & Summary")
                .domain("CANDIDATE")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EXACT_PHRASE))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("Distributed Systems Architect"))
                .build());
        candidateFields.add(SearchableFieldDescriptorDto.builder()
                .field("currentCompany")
                .displayName("Current Employer")
                .domain("CANDIDATE")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("BHU Cloud Labs", "Google"))
                .build());
        candidateFields.add(SearchableFieldDescriptorDto.builder()
                .field("location")
                .displayName("Location")
                .domain("CANDIDATE")
                .fieldType(QueryBuilderFieldType.LOCATION)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS, QueryBuilderOperator.WITHIN))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("Bengaluru", "Hyderabad", "Mumbai"))
                .build());
        candidateFields.add(SearchableFieldDescriptorDto.builder()
                .field("experience")
                .displayName("Experience (Years)")
                .domain("CANDIDATE")
                .fieldType(QueryBuilderFieldType.NUMBER)
                .allowedOperators(List.of(QueryBuilderOperator.GREATER_THAN_OR_EQUAL, QueryBuilderOperator.LESS_THAN_OR_EQUAL, QueryBuilderOperator.EQUALS, QueryBuilderOperator.BETWEEN))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("3", "5", "10"))
                .build());
        domainFields.put("CANDIDATE", Collections.unmodifiableList(candidateFields));

        // 3. COMPANY FIELDS
        List<SearchableFieldDescriptorDto> companyFields = new ArrayList<>();
        companyFields.add(SearchableFieldDescriptorDto.builder()
                .field("name")
                .displayName("Company Name")
                .domain("COMPANY")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS, QueryBuilderOperator.STARTS_WITH))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("BHU Systems", "Google", "Flipkart"))
                .build());
        companyFields.add(SearchableFieldDescriptorDto.builder()
                .field("industry")
                .displayName("Industry Sector")
                .domain("COMPANY")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Software & IT", "Fintech", "Healthcare"))
                .build());
        companyFields.add(SearchableFieldDescriptorDto.builder()
                .field("location")
                .displayName("Headquarters Location")
                .domain("COMPANY")
                .fieldType(QueryBuilderFieldType.LOCATION)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Bengaluru", "Hyderabad", "San Francisco"))
                .build());
        companyFields.add(SearchableFieldDescriptorDto.builder()
                .field("verified")
                .displayName("Verified Organization")
                .domain("COMPANY")
                .fieldType(QueryBuilderFieldType.BOOLEAN)
                .allowedOperators(List.of(QueryBuilderOperator.IS_TRUE, QueryBuilderOperator.IS_FALSE))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("true", "false"))
                .build());
        domainFields.put("COMPANY", Collections.unmodifiableList(companyFields));

        // 4. DOCUMENT FIELDS (Role-restricted to recruiters and admins)
        List<SearchableFieldDescriptorDto> documentFields = new ArrayList<>();
        documentFields.add(SearchableFieldDescriptorDto.builder()
                .field("title")
                .displayName("Document Title")
                .domain("DOCUMENT")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.EQUALS))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("Recruitment Policy 2026", "Interview Guidelines"))
                .build());
        documentFields.add(SearchableFieldDescriptorDto.builder()
                .field("category")
                .displayName("Document Category")
                .domain("DOCUMENT")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS))
                .requiresRecruiterOrAdmin(true)
                .exampleValues(List.of("POLICY", "TEMPLATE", "GUIDELINE"))
                .build());
        domainFields.put("DOCUMENT", Collections.unmodifiableList(documentFields));

        // 5. UNIVERSAL (ALL) FIELDS
        List<SearchableFieldDescriptorDto> universalFields = new ArrayList<>();
        universalFields.add(SearchableFieldDescriptorDto.builder()
                .field("skills")
                .displayName("Skills / Keywords")
                .domain("UNIVERSAL")
                .fieldType(QueryBuilderFieldType.TEXT)
                .allowedOperators(List.of(QueryBuilderOperator.CONTAINS, QueryBuilderOperator.CONTAINS_ALL, QueryBuilderOperator.CONTAINS_ANY))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Java", "Python", "Cloud"))
                .build());
        universalFields.add(SearchableFieldDescriptorDto.builder()
                .field("location")
                .displayName("Location")
                .domain("UNIVERSAL")
                .fieldType(QueryBuilderFieldType.LOCATION)
                .allowedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS))
                .requiresRecruiterOrAdmin(false)
                .exampleValues(List.of("Bengaluru", "Hyderabad"))
                .build());
        domainFields.put("UNIVERSAL", Collections.unmodifiableList(universalFields));
        domainFields.put("ALL", Collections.unmodifiableList(universalFields));
    }

    public List<SearchableFieldDescriptorDto> getAuthorizedFields(String domain, SearchPrincipal principal) {
        String normalizedDomain = (domain == null || domain.isBlank()) ? "JOB" : domain.trim().toUpperCase(Locale.ROOT);
        List<SearchableFieldDescriptorDto> allFields = domainFields.getOrDefault(normalizedDomain, domainFields.get("JOB"));

        boolean isPrivileged = authorizationService != null && authorizationService.isRecruiterOrAdmin(principal);

        return allFields.stream()
                .filter(f -> !f.isRequiresRecruiterOrAdmin() || isPrivileged)
                .toList();
    }

    public Optional<SearchableFieldDescriptorDto> findField(String domain, String fieldName) {
        if (fieldName == null || fieldName.isBlank()) {
            return Optional.empty();
        }
        String normalizedDomain = (domain == null || domain.isBlank()) ? "JOB" : domain.trim().toUpperCase(Locale.ROOT);
        List<SearchableFieldDescriptorDto> fields = domainFields.getOrDefault(normalizedDomain, domainFields.get("JOB"));

        return fields.stream()
                .filter(f -> f.getField().equalsIgnoreCase(fieldName.trim()))
                .findFirst();
    }

    public void validateFieldAccess(String domain, String fieldName, SearchPrincipal principal) {
        Optional<SearchableFieldDescriptorDto> descriptorOpt = findField(domain, fieldName);
        if (descriptorOpt.isEmpty()) {
            throw new QueryBuilderValidationException("Unsupported field '" + fieldName + "' for search domain '" + domain + "'");
        }
        SearchableFieldDescriptorDto descriptor = descriptorOpt.get();
        if (descriptor.isRequiresRecruiterOrAdmin()) {
            if (authorizationService != null && !authorizationService.isRecruiterOrAdmin(principal)) {
                throw new QueryBuilderValidationException("Access restricted: field '" + fieldName + "' requires recruiter or administrator authorization.");
            }
        }
    }
}
