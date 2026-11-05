package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.retrieval.SearchFieldDefinition.FieldMappingKind;
import com.hyrrapp.search.security.SearchPrincipal;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Governed registry and allowlist of approved searchable fields for field-specific Boolean search (Module 61).
 *
 * <p>Guarantees:
 * <ul>
 *   <li>Only explicitly approved canonical fields can be queried via {@code field:value} syntax.</li>
 *   <li>Prohibits arbitrary internal, private, or sensitive fields (e.g. password, salaryMin, ssn, fileChecksum).</li>
 *   <li>Enforces role-based access control (e.g. candidate fields restricted to recruiters/admins).</li>
 * </ul>
 */
@Component
public class BooleanSearchFieldRegistry {

    public record GovernedFieldMapping(
            String canonicalAlias,
            String openSearchFieldPath,
            FieldMappingKind mappingKind,
            float boost,
            boolean requiresRecruiterOrAdmin
    ) {}

    private final Map<SearchEntityType, Map<String, GovernedFieldMapping>> fieldMappingsByEntity = new EnumMap<>(SearchEntityType.class);
    private final Set<String> allAllowedAliases = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public BooleanSearchFieldRegistry() {
        initializeRegistry();
    }

    private void initializeRegistry() {
        // 1. JOB FIELDS
        Map<String, GovernedFieldMapping> jobFields = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        addField(jobFields, "skill", "attributes.skills", FieldMappingKind.NORMALIZED_KEYWORD, 3.5f, false);
        addField(jobFields, "skills", "attributes.skills", FieldMappingKind.NORMALIZED_KEYWORD, 3.5f, false);
        addField(jobFields, "title", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, false);
        addField(jobFields, "company", "attributes.companyName", FieldMappingKind.ANALYZED_TEXT, 2.0f, false);
        addField(jobFields, "companyname", "attributes.companyName", FieldMappingKind.ANALYZED_TEXT, 2.0f, false);
        addField(jobFields, "location", "attributes.location", FieldMappingKind.ANALYZED_TEXT, 1.5f, false);
        addField(jobFields, "department", "attributes.department", FieldMappingKind.ANALYZED_TEXT, 1.5f, false);
        addField(jobFields, "workmode", "attributes.workMode", FieldMappingKind.NORMALIZED_KEYWORD, 1.0f, false);
        addField(jobFields, "employmenttype", "attributes.employmentType", FieldMappingKind.NORMALIZED_KEYWORD, 1.0f, false);
        addField(jobFields, "experience", "attributes.experienceLevel", FieldMappingKind.NORMALIZED_KEYWORD, 1.0f, false);
        fieldMappingsByEntity.put(SearchEntityType.JOB, Collections.unmodifiableMap(jobFields));

        // 2. CANDIDATE FIELDS (Role-restricted to recruiters and admins)
        Map<String, GovernedFieldMapping> candidateFields = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        addField(candidateFields, "skill", "attributes.skills", FieldMappingKind.NORMALIZED_KEYWORD, 3.5f, true);
        addField(candidateFields, "skills", "attributes.skills", FieldMappingKind.NORMALIZED_KEYWORD, 3.5f, true);
        addField(candidateFields, "title", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, true);
        addField(candidateFields, "name", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, true);
        addField(candidateFields, "headline", "attributes.headline", FieldMappingKind.ANALYZED_TEXT, 2.5f, true);
        addField(candidateFields, "company", "attributes.currentCompany", FieldMappingKind.ANALYZED_TEXT, 1.5f, true);
        addField(candidateFields, "currentcompany", "attributes.currentCompany", FieldMappingKind.ANALYZED_TEXT, 1.5f, true);
        addField(candidateFields, "location", "attributes.location", FieldMappingKind.ANALYZED_TEXT, 1.5f, true);
        addField(candidateFields, "experience", "attributes.experienceYears", FieldMappingKind.NORMALIZED_KEYWORD, 1.0f, true);
        fieldMappingsByEntity.put(SearchEntityType.CANDIDATE, Collections.unmodifiableMap(candidateFields));

        // 3. COMPANY FIELDS
        Map<String, GovernedFieldMapping> companyFields = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        addField(companyFields, "name", "title", FieldMappingKind.ANALYZED_TEXT, 3.5f, false);
        addField(companyFields, "title", "title", FieldMappingKind.ANALYZED_TEXT, 3.5f, false);
        addField(companyFields, "company", "title", FieldMappingKind.ANALYZED_TEXT, 3.5f, false);
        addField(companyFields, "industry", "attributes.industry", FieldMappingKind.NORMALIZED_KEYWORD, 2.5f, false);
        addField(companyFields, "location", "attributes.location", FieldMappingKind.ANALYZED_TEXT, 1.5f, false);
        fieldMappingsByEntity.put(SearchEntityType.COMPANY, Collections.unmodifiableMap(companyFields));

        // 4. DOCUMENT FIELDS (Tenant-restricted)
        Map<String, GovernedFieldMapping> documentFields = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        addField(documentFields, "title", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, true);
        addField(documentFields, "category", "attributes.documentCategory", FieldMappingKind.NORMALIZED_KEYWORD, 2.0f, true);
        addField(documentFields, "documentcategory", "attributes.documentCategory", FieldMappingKind.NORMALIZED_KEYWORD, 2.0f, true);
        addField(documentFields, "filename", "attributes.originalFilename", FieldMappingKind.ANALYZED_TEXT, 2.5f, true);
        addField(documentFields, "originalfilename", "attributes.originalFilename", FieldMappingKind.ANALYZED_TEXT, 2.5f, true);
        fieldMappingsByEntity.put(SearchEntityType.DOCUMENT, Collections.unmodifiableMap(documentFields));
    }

    private void addField(Map<String, GovernedFieldMapping> map, String alias, String path, FieldMappingKind kind, float boost, boolean recruiterOnly) {
        GovernedFieldMapping mapping = new GovernedFieldMapping(alias.toLowerCase(Locale.ROOT), path, kind, boost, recruiterOnly);
        map.put(alias.toLowerCase(Locale.ROOT), mapping);
        allAllowedAliases.add(alias.toLowerCase(Locale.ROOT));
    }

    /**
     * Checks if a field qualifier alias is a recognized field in the allowlist across any domain.
     */
    public boolean isAllowedField(String fieldAlias) {
        if (fieldAlias == null || fieldAlias.isBlank()) {
            return false;
        }
        return allAllowedAliases.contains(fieldAlias.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Resolves the field mapping for a specific entity type, or returns empty if unsupported for that entity.
     */
    public Optional<GovernedFieldMapping> resolveField(SearchEntityType entityType, String fieldAlias) {
        if (entityType == null || fieldAlias == null) {
            return Optional.empty();
        }
        Map<String, GovernedFieldMapping> fields = fieldMappingsByEntity.get(entityType);
        if (fields == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(fields.get(fieldAlias.trim().toLowerCase(Locale.ROOT)));
    }

    /**
     * Validates that the principal is authorized to query the specified field on the target entity type.
     */
    public void validateFieldAccess(SearchEntityType entityType, String fieldAlias, SearchPrincipal principal) {
        if (!isAllowedField(fieldAlias)) {
            throw new BooleanQueryValidationException("Unsupported field qualifier: '" + fieldAlias + "'. Supported fields include: "
                    + String.join(", ", allAllowedAliases));
        }

        if (entityType != null) {
            Optional<GovernedFieldMapping> mappingOpt = resolveField(entityType, fieldAlias);
            if (mappingOpt.isEmpty()) {
                throw new BooleanQueryValidationException("Field qualifier '" + fieldAlias + "' is not supported for domain '" + entityType.getCode() + "'");
            }

            GovernedFieldMapping mapping = mappingOpt.get();
            if (mapping.requiresRecruiterOrAdmin()) {
                boolean isAuthorized = isRecruiterOrAdmin(principal);
                if (!isAuthorized) {
                    throw new BooleanQueryValidationException("Field qualifier '" + fieldAlias + "' in domain '"
                            + entityType.getCode() + "' requires recruiter or administrator authorization");
                }
            }
        }
    }

    private boolean isRecruiterOrAdmin(SearchPrincipal principal) {
        if (principal == null || principal.getRole() == null) {
            return false;
        }
        String role = principal.getRole().toUpperCase(Locale.ROOT);
        return role.contains("RECRUITER")
                || role.contains("COMPANY_ADMIN")
                || role.contains("COMPANY_OWNER")
                || role.contains("HIRING_MANAGER")
                || role.contains("ADMIN");
    }
}
