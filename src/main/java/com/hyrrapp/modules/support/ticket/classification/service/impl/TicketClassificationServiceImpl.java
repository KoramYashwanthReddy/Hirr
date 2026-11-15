package com.hyrrapp.modules.support.ticket.classification.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.classification.dto.*;
import com.hyrrapp.modules.support.ticket.classification.service.TicketClassificationService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TicketClassificationServiceImpl implements TicketClassificationService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/ticket-classification-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<Long, CategoryDto> categoriesById = new ConcurrentHashMap<>();
    private final Map<String, CategoryDto> categoriesByCode = new ConcurrentHashMap<>();

    private final Map<Long, SubcategoryDto> subcategoriesById = new ConcurrentHashMap<>();
    private final Map<String, SubcategoryDto> subcategoriesByCode = new ConcurrentHashMap<>();

    private final Map<Long, TagDto> tagsById = new ConcurrentHashMap<>();
    private final Map<String, TagDto> tagsByKey = new ConcurrentHashMap<>();

    private final Map<Long, CustomFieldDefinitionDto> fieldsById = new ConcurrentHashMap<>();
    private final Map<String, CustomFieldDefinitionDto> fieldsByKey = new ConcurrentHashMap<>();

    private final AtomicLong categoryIdCounter = new AtomicLong(100);
    private final AtomicLong subcategoryIdCounter = new AtomicLong(100);
    private final AtomicLong tagIdCounter = new AtomicLong(100);
    private final AtomicLong fieldIdCounter = new AtomicLong(100);

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Ticket classification catalog not found at {}, initializing fallback defaults", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                categoriesById.clear();
                categoriesByCode.clear();
                if (root.has("categories")) {
                    root.path("categories").forEach(cNode -> {
                        CategoryDto cat = CategoryDto.builder()
                                .id(cNode.path("id").asLong())
                                .code(cNode.path("code").asText())
                                .name(cNode.path("name").asText())
                                .description(cNode.hasNonNull("description") ? cNode.path("description").asText() : null)
                                .isActive(cNode.path("isActive").asBoolean(true))
                                .displayOrder(cNode.path("displayOrder").asInt(0))
                                .applicableScope(cNode.path("applicableScope").asText("ALL"))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        categoriesById.put(cat.getId(), cat);
                        categoriesByCode.put(cat.getCode().toUpperCase(), cat);
                    });
                }

                subcategoriesById.clear();
                subcategoriesByCode.clear();
                if (root.has("subcategories")) {
                    root.path("subcategories").forEach(scNode -> {
                        Long catId = scNode.path("categoryId").asLong();
                        CategoryDto parent = categoriesById.get(catId);
                        SubcategoryDto sub = SubcategoryDto.builder()
                                .id(scNode.path("id").asLong())
                                .categoryId(catId)
                                .categoryCode(parent != null ? parent.getCode() : null)
                                .categoryName(parent != null ? parent.getName() : null)
                                .code(scNode.path("code").asText())
                                .name(scNode.path("name").asText())
                                .description(scNode.hasNonNull("description") ? scNode.path("description").asText() : null)
                                .isActive(scNode.path("isActive").asBoolean(true))
                                .displayOrder(scNode.path("displayOrder").asInt(0))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        subcategoriesById.put(sub.getId(), sub);
                        subcategoriesByCode.put(sub.getCode().toUpperCase(), sub);
                    });
                }

                tagsById.clear();
                tagsByKey.clear();
                if (root.has("tags")) {
                    root.path("tags").forEach(tNode -> {
                        TagDto tag = TagDto.builder()
                                .id(tNode.path("id").asLong())
                                .tagKey(tNode.path("tagKey").asText().toLowerCase())
                                .name(tNode.path("name").asText())
                                .description(tNode.hasNonNull("description") ? tNode.path("description").asText() : null)
                                .isActive(tNode.path("isActive").asBoolean(true))
                                .scope(tNode.path("scope").asText("GLOBAL"))
                                .usageCount(0)
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        tagsById.put(tag.getId(), tag);
                        tagsByKey.put(tag.getTagKey(), tag);
                    });
                }

                fieldsById.clear();
                fieldsByKey.clear();
                if (root.has("customFields")) {
                    root.path("customFields").forEach(fNode -> {
                        List<CustomFieldOptionDto> options = new ArrayList<>();
                        if (fNode.has("options") && fNode.get("options").isArray()) {
                            fNode.get("options").forEach(optNode -> options.add(
                                    new CustomFieldOptionDto(optNode.path("id").asText(), optNode.path("label").asText())
                            ));
                        }

                        CustomFieldDefinitionDto field = CustomFieldDefinitionDto.builder()
                                .id(fNode.path("id").asLong())
                                .fieldKey(fNode.path("fieldKey").asText())
                                .label(fNode.path("label").asText())
                                .helpText(fNode.hasNonNull("helpText") ? fNode.path("helpText").asText() : null)
                                .fieldType(fNode.path("fieldType").asText("TEXT"))
                                .isRequired(fNode.path("isRequired").asBoolean(false))
                                .isActive(fNode.path("isActive").asBoolean(true))
                                .displayOrder(fNode.path("displayOrder").asInt(0))
                                .categoryId(fNode.hasNonNull("categoryId") ? fNode.path("categoryId").asLong() : null)
                                .subcategoryId(fNode.hasNonNull("subcategoryId") ? fNode.path("subcategoryId").asLong() : null)
                                .audience(fNode.path("audience").asText("ALL"))
                                .options(options)
                                .minLength(fNode.hasNonNull("minLength") ? fNode.path("minLength").asInt() : null)
                                .maxLength(fNode.hasNonNull("maxLength") ? fNode.path("maxLength").asInt() : null)
                                .minValue(fNode.hasNonNull("minValue") ? fNode.path("minValue").asDouble() : null)
                                .maxValue(fNode.hasNonNull("maxValue") ? fNode.path("maxValue").asDouble() : null)
                                .defaultValue(fNode.hasNonNull("defaultValue") ? fNode.path("defaultValue").asText() : null)
                                .version(fNode.path("version").asLong(1))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        fieldsById.put(field.getId(), field);
                        fieldsByKey.put(field.getFieldKey(), field);
                    });
                }

                log.info("Loaded {} categories, {} subcategories, {} tags, and {} custom fields from catalog",
                        categoriesById.size(), subcategoriesById.size(), tagsById.size(), fieldsById.size());
            }
        } catch (Exception e) {
            log.error("Failed to load ticket classification catalog: {}", e.getMessage(), e);
            initFallback();
        }
    }

    private void initFallback() {
        CategoryDto cat = CategoryDto.builder()
                .id(1L)
                .code("TECHNICAL_ISSUES")
                .name("Technical Issues")
                .description("Webhooks, API keys, system errors")
                .isActive(true)
                .displayOrder(1)
                .applicableScope("ALL")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        categoriesById.put(cat.getId(), cat);
        categoriesByCode.put(cat.getCode(), cat);
    }

    @Override
    public ClassificationSummaryDto getSummary() {
        int totalCats = categoriesById.size();
        int activeCats = (int) categoriesById.values().stream().filter(CategoryDto::isActive).count();

        int totalSubs = subcategoriesById.size();
        int activeSubs = (int) subcategoriesById.values().stream().filter(SubcategoryDto::isActive).count();

        int totalTags = tagsById.size();
        int activeTags = (int) tagsById.values().stream().filter(TagDto::isActive).count();

        int totalFields = fieldsById.size();
        int activeFields = (int) fieldsById.values().stream().filter(CustomFieldDefinitionDto::isActive).count();

        List<String> invariants = List.of(
                "Hierarchical Category/Subcategory Validation: Subcategories must strictly belong to the specified parent category",
                "Active Classification Invariant: Inactive categories, subcategories, or tags cannot be used for new ticket submissions",
                "Server-Side Custom Field Enforcement: Required, type, length, range, and select option constraints are evaluated server-side",
                "Audience Isolation: Agent-only custom fields are strictly filtered out from customer-facing APIs and submissions",
                "Historical Data Preservation: Deactivating categories, subcategories, tags, or fields never deletes or corrupts historical ticket values",
                "Tag Normalization & Deduplication: Tags are stored in canonical lower-case normalized form; duplicate associations are rejected"
        );

        return ClassificationSummaryDto.builder()
                .totalCategories(totalCats)
                .activeCategories(activeCats)
                .totalSubcategories(totalSubs)
                .activeSubcategories(activeSubs)
                .totalTags(totalTags)
                .activeTags(activeTags)
                .totalCustomFields(totalFields)
                .activeCustomFields(activeFields)
                .securityInvariants(invariants)
                .build();
    }

    @Override
    public List<CategoryDto> getCategories(boolean activeOnly, String scope) {
        return categoriesById.values().stream()
                .filter(c -> !activeOnly || c.isActive())
                .filter(c -> scope == null || scope.isBlank() || "ALL".equalsIgnoreCase(c.getApplicableScope()) || scope.equalsIgnoreCase(c.getApplicableScope()))
                .map(c -> {
                    int subCount = (int) subcategoriesById.values().stream()
                            .filter(s -> s.getCategoryId().equals(c.getId()) && (!activeOnly || s.isActive()))
                            .count();
                    c.setSubcategoriesCount(subCount);
                    return c;
                })
                .sorted(Comparator.comparingInt(CategoryDto::getDisplayOrder).thenComparing(CategoryDto::getName))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<CategoryDto> getCategoryById(Long id) {
        if (id == null) return Optional.empty();
        CategoryDto cat = categoriesById.get(id);
        if (cat != null) {
            int subCount = (int) subcategoriesById.values().stream()
                    .filter(s -> s.getCategoryId().equals(cat.getId()))
                    .count();
            cat.setSubcategoriesCount(subCount);
        }
        return Optional.ofNullable(cat);
    }

    @Override
    public CategoryDto createCategory(CreateCategoryRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (categoriesByCode.containsKey(code)) {
            throw new BadRequestException("Category code '" + code + "' already exists");
        }

        Long id = categoryIdCounter.incrementAndGet();
        CategoryDto cat = CategoryDto.builder()
                .id(id)
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .isActive(request.isActive())
                .displayOrder(request.getDisplayOrder())
                .applicableScope(request.getApplicableScope() != null ? request.getApplicableScope().trim().toUpperCase() : "ALL")
                .subcategoriesCount(0)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        categoriesById.put(id, cat);
        categoriesByCode.put(code, cat);
        log.info("Created support ticket category {} ({})", cat.getName(), code);
        return cat;
    }

    @Override
    public CategoryDto updateCategoryStatus(Long id, boolean active) {
        CategoryDto cat = categoriesById.get(id);
        if (cat == null) {
            throw new ResourceNotFoundException("Category", "id", id);
        }
        cat.setActive(active);
        cat.setUpdatedAt(Instant.now());
        log.info("Updated category {} active status to {}", id, active);
        return cat;
    }

    @Override
    public List<SubcategoryDto> getSubcategoriesByCategory(Long categoryId, boolean activeOnly) {
        if (categoryId == null) return Collections.emptyList();
        return subcategoriesById.values().stream()
                .filter(s -> s.getCategoryId().equals(categoryId))
                .filter(s -> !activeOnly || s.isActive())
                .sorted(Comparator.comparingInt(SubcategoryDto::getDisplayOrder).thenComparing(SubcategoryDto::getName))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<SubcategoryDto> getSubcategoryById(Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(subcategoriesById.get(id));
    }

    @Override
    public SubcategoryDto createSubcategory(CreateSubcategoryRequest request) {
        CategoryDto parent = categoriesById.get(request.getCategoryId());
        if (parent == null) {
            throw new BadRequestException("Parent category with ID " + request.getCategoryId() + " does not exist");
        }

        String code = request.getCode().trim().toUpperCase();
        if (subcategoriesByCode.containsKey(code)) {
            throw new BadRequestException("Subcategory code '" + code + "' already exists");
        }

        Long id = subcategoryIdCounter.incrementAndGet();
        SubcategoryDto sub = SubcategoryDto.builder()
                .id(id)
                .categoryId(parent.getId())
                .categoryCode(parent.getCode())
                .categoryName(parent.getName())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .isActive(request.isActive())
                .displayOrder(request.getDisplayOrder())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        subcategoriesById.put(id, sub);
        subcategoriesByCode.put(code, sub);
        log.info("Created support subcategory {} ({}) under category {}", sub.getName(), code, parent.getCode());
        return sub;
    }

    @Override
    public SubcategoryDto updateSubcategoryStatus(Long id, boolean active) {
        SubcategoryDto sub = subcategoriesById.get(id);
        if (sub == null) {
            throw new ResourceNotFoundException("Subcategory", "id", id);
        }
        sub.setActive(active);
        sub.setUpdatedAt(Instant.now());
        log.info("Updated subcategory {} active status to {}", id, active);
        return sub;
    }

    @Override
    public List<TagDto> getTags(boolean activeOnly, String scope) {
        return tagsById.values().stream()
                .filter(t -> !activeOnly || t.isActive())
                .filter(t -> scope == null || scope.isBlank() || "GLOBAL".equalsIgnoreCase(t.getScope()) || scope.equalsIgnoreCase(t.getScope()))
                .sorted(Comparator.comparing(TagDto::getTagKey))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<TagDto> getTagByKey(String tagKey) {
        if (tagKey == null) return Optional.empty();
        return Optional.ofNullable(tagsByKey.get(tagKey.trim().toLowerCase()));
    }

    @Override
    public TagDto createTag(CreateTagRequest request) {
        String key = request.getTagKey().trim().toLowerCase();
        if (tagsByKey.containsKey(key)) {
            throw new BadRequestException("Tag key '" + key + "' already exists");
        }

        Long id = tagIdCounter.incrementAndGet();
        TagDto tag = TagDto.builder()
                .id(id)
                .tagKey(key)
                .name(request.getName().trim())
                .description(request.getDescription())
                .isActive(request.isActive())
                .scope(request.getScope() != null ? request.getScope().trim().toUpperCase() : "GLOBAL")
                .usageCount(0)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        tagsById.put(id, tag);
        tagsByKey.put(key, tag);
        log.info("Created support ticket tag {}", key);
        return tag;
    }

    @Override
    public TagDto updateTagStatus(Long id, boolean active) {
        TagDto tag = tagsById.get(id);
        if (tag == null) {
            throw new ResourceNotFoundException("Tag", "id", id);
        }
        tag.setActive(active);
        tag.setUpdatedAt(Instant.now());
        log.info("Updated tag {} active status to {}", id, active);
        return tag;
    }

    @Override
    public void recordTagUsage(List<String> tagKeys) {
        if (tagKeys == null) return;
        for (String k : tagKeys) {
            TagDto tag = tagsByKey.get(k.trim().toLowerCase());
            if (tag != null) {
                tag.setUsageCount(tag.getUsageCount() + 1);
            }
        }
    }

    @Override
    public List<CustomFieldDefinitionDto> getApplicableCustomFields(Long categoryId, Long subcategoryId, String audience, boolean activeOnly) {
        return fieldsById.values().stream()
                .filter(f -> !activeOnly || f.isActive())
                .filter(f -> {
                    // Check audience:
                    // If audience is CUSTOMER, only include ALL or CUSTOMER
                    if ("CUSTOMER".equalsIgnoreCase(audience)) {
                        return "ALL".equalsIgnoreCase(f.getAudience()) || "CUSTOMER".equalsIgnoreCase(f.getAudience());
                    }
                    return true;
                })
                .filter(f -> {
                    // Global fields (categoryId is null) apply to everything
                    if (f.getCategoryId() == null) {
                        return true;
                    }
                    // If field has a categoryId, it must match the requested categoryId
                    if (categoryId == null || !f.getCategoryId().equals(categoryId)) {
                        return false;
                    }
                    // If field has a subcategoryId, it must match the requested subcategoryId
                    if (f.getSubcategoryId() != null) {
                        return subcategoryId != null && f.getSubcategoryId().equals(subcategoryId);
                    }
                    return true;
                })
                .sorted(Comparator.comparingInt(CustomFieldDefinitionDto::getDisplayOrder).thenComparing(CustomFieldDefinitionDto::getLabel))
                .collect(Collectors.toList());
    }

    @Override
    public List<CustomFieldDefinitionDto> getAllCustomFields() {
        return fieldsById.values().stream()
                .sorted(Comparator.comparingInt(CustomFieldDefinitionDto::getDisplayOrder).thenComparing(CustomFieldDefinitionDto::getLabel))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<CustomFieldDefinitionDto> getCustomFieldById(Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(fieldsById.get(id));
    }

    @Override
    public CustomFieldDefinitionDto createCustomFieldDefinition(CreateCustomFieldDefinitionRequest request) {
        String key = request.getFieldKey().trim().toLowerCase();
        if (fieldsByKey.containsKey(key)) {
            throw new BadRequestException("Custom field key '" + key + "' already exists");
        }

        // Validate category if specified
        if (request.getCategoryId() != null && !categoriesById.containsKey(request.getCategoryId())) {
            throw new BadRequestException("Specified category ID " + request.getCategoryId() + " does not exist");
        }

        // Validate subcategory if specified
        if (request.getSubcategoryId() != null) {
            SubcategoryDto sub = subcategoriesById.get(request.getSubcategoryId());
            if (sub == null) {
                throw new BadRequestException("Specified subcategory ID " + request.getSubcategoryId() + " does not exist");
            }
            if (request.getCategoryId() != null && !sub.getCategoryId().equals(request.getCategoryId())) {
                throw new BadRequestException("Subcategory " + sub.getId() + " does not belong to category " + request.getCategoryId());
            }
        }

        Long id = fieldIdCounter.incrementAndGet();
        CustomFieldDefinitionDto def = CustomFieldDefinitionDto.builder()
                .id(id)
                .fieldKey(key)
                .label(request.getLabel().trim())
                .helpText(request.getHelpText())
                .fieldType(request.getFieldType().trim().toUpperCase())
                .isRequired(request.isRequired())
                .isActive(request.isActive())
                .displayOrder(request.getDisplayOrder())
                .categoryId(request.getCategoryId())
                .subcategoryId(request.getSubcategoryId())
                .audience(request.getAudience() != null ? request.getAudience().trim().toUpperCase() : "ALL")
                .options(request.getOptions() != null ? request.getOptions() : Collections.emptyList())
                .minLength(request.getMinLength())
                .maxLength(request.getMaxLength())
                .minValue(request.getMinValue())
                .maxValue(request.getMaxValue())
                .defaultValue(request.getDefaultValue())
                .version(1)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        fieldsById.put(id, def);
        fieldsByKey.put(key, def);
        log.info("Created custom field definition {} ({})", def.getLabel(), key);
        return def;
    }

    @Override
    public CustomFieldDefinitionDto updateCustomFieldStatus(Long id, boolean active) {
        CustomFieldDefinitionDto def = fieldsById.get(id);
        if (def == null) {
            throw new ResourceNotFoundException("CustomFieldDefinition", "id", id);
        }
        def.setActive(active);
        def.setUpdatedAt(Instant.now());
        log.info("Updated custom field definition {} active status to {}", id, active);
        return def;
    }

    @Override
    public void validateCategoryAndSubcategory(Long categoryId, Long subcategoryId) {
        if (categoryId != null) {
            CategoryDto cat = categoriesById.get(categoryId);
            if (cat == null) {
                throw new BadRequestException("Selected category ID " + categoryId + " does not exist");
            }
            if (!cat.isActive()) {
                throw new BadRequestException("Selected category '" + cat.getName() + "' is inactive and cannot be used for new tickets");
            }

            if (subcategoryId != null) {
                SubcategoryDto sub = subcategoriesById.get(subcategoryId);
                if (sub == null) {
                    throw new BadRequestException("Selected subcategory ID " + subcategoryId + " does not exist");
                }
                if (!sub.isActive()) {
                    throw new BadRequestException("Selected subcategory '" + sub.getName() + "' is inactive and cannot be used for new tickets");
                }
                if (!sub.getCategoryId().equals(categoryId)) {
                    throw new BadRequestException("Subcategory '" + sub.getName() + "' does not belong to category '" + cat.getName() + "'");
                }
            }
        } else if (subcategoryId != null) {
            throw new BadRequestException("Cannot specify a subcategory without specifying a parent category");
        }
    }

    @Override
    public List<String> validateAndNormalizeTags(List<String> tagKeys) {
        if (tagKeys == null || tagKeys.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : tagKeys) {
            if (raw == null || raw.isBlank()) continue;
            String key = raw.trim().toLowerCase();
            TagDto tag = tagsByKey.get(key);
            if (tag == null) {
                throw new BadRequestException("Tag '" + key + "' is not a recognized support tag");
            }
            if (!tag.isActive()) {
                throw new BadRequestException("Tag '" + key + "' is currently inactive and cannot be assigned");
            }
            normalized.add(key);
        }
        return new ArrayList<>(normalized);
    }

    @Override
    public List<CustomFieldValueDto> validateAndPrepareCustomFieldValues(
            Long categoryId, Long subcategoryId, Map<String, Object> submittedValues, String audience) {

        List<CustomFieldDefinitionDto> applicableFields = getApplicableCustomFields(categoryId, subcategoryId, audience, true);
        Map<String, CustomFieldDefinitionDto> fieldMap = applicableFields.stream()
                .collect(Collectors.toMap(CustomFieldDefinitionDto::getFieldKey, f -> f));

        Map<String, Object> values = submittedValues != null ? submittedValues : Collections.emptyMap();
        List<CustomFieldValueDto> prepared = new ArrayList<>();

        // 1. Verify all required applicable fields are present
        for (CustomFieldDefinitionDto def : applicableFields) {
            Object raw = values.get(def.getFieldKey());
            boolean isEmpty = raw == null || (raw instanceof String && ((String) raw).trim().isEmpty());

            if (def.isRequired() && isEmpty) {
                throw new BadRequestException("Custom field '" + def.getLabel() + "' is required");
            }
        }

        // 2. Validate and cast each submitted value
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String key = entry.getKey();
            Object raw = entry.getValue();
            if (raw == null || (raw instanceof String && ((String) raw).trim().isEmpty())) {
                continue;
            }

            CustomFieldDefinitionDto def = fieldMap.get(key);
            if (def == null) {
                // If submitted field key does not exist or is not applicable
                CustomFieldDefinitionDto existingGlobal = fieldsByKey.get(key);
                if (existingGlobal != null) {
                    if ("AGENT".equalsIgnoreCase(existingGlobal.getAudience()) && "CUSTOMER".equalsIgnoreCase(audience)) {
                        throw new BadRequestException("Agent-only custom field '" + key + "' cannot be submitted by customer");
                    }
                    throw new BadRequestException("Custom field '" + existingGlobal.getLabel() + "' is not applicable to selected category");
                }
                throw new BadRequestException("Unknown custom field key '" + key + "'");
            }

            CustomFieldValueDto valDto = validateFieldValue(def, raw);
            prepared.add(valDto);
        }

        return prepared;
    }

    private CustomFieldValueDto validateFieldValue(CustomFieldDefinitionDto def, Object raw) {
        String type = def.getFieldType().toUpperCase();
        CustomFieldValueDto.CustomFieldValueDtoBuilder builder = CustomFieldValueDto.builder()
                .fieldId(def.getId())
                .fieldKey(def.getFieldKey())
                .fieldType(type)
                .rawValue(raw);

        switch (type) {
            case "TEXT" -> {
                String str = String.valueOf(raw).trim();
                if (def.getMinLength() != null && str.length() < def.getMinLength()) {
                    throw new BadRequestException("Field '" + def.getLabel() + "' must be at least " + def.getMinLength() + " characters");
                }
                if (def.getMaxLength() != null && str.length() > def.getMaxLength()) {
                    throw new BadRequestException("Field '" + def.getLabel() + "' cannot exceed " + def.getMaxLength() + " characters");
                }
                builder.valueText(str);
            }
            case "LONG_TEXT" -> {
                String str = String.valueOf(raw).trim();
                int max = def.getMaxLength() != null ? def.getMaxLength() : 5000;
                if (str.length() > max) {
                    throw new BadRequestException("Field '" + def.getLabel() + "' exceeds maximum allowed length of " + max + " characters");
                }
                builder.valueText(str);
            }
            case "NUMBER" -> {
                double num;
                if (raw instanceof Number) {
                    num = ((Number) raw).doubleValue();
                } else {
                    try {
                        num = Double.parseDouble(String.valueOf(raw).trim());
                    } catch (NumberFormatException e) {
                        throw new BadRequestException("Field '" + def.getLabel() + "' must be a valid number");
                    }
                }
                if (def.getMinValue() != null && num < def.getMinValue()) {
                    throw new BadRequestException("Field '" + def.getLabel() + "' cannot be less than " + def.getMinValue());
                }
                if (def.getMaxValue() != null && num > def.getMaxValue()) {
                    throw new BadRequestException("Field '" + def.getLabel() + "' cannot exceed " + def.getMaxValue());
                }
                builder.valueNumber(num);
            }
            case "BOOLEAN" -> {
                boolean bool;
                if (raw instanceof Boolean) {
                    bool = (Boolean) raw;
                } else {
                    String str = String.valueOf(raw).trim().toLowerCase();
                    if ("true".equals(str)) {
                        bool = true;
                    } else if ("false".equals(str)) {
                        bool = false;
                    } else {
                        throw new BadRequestException("Field '" + def.getLabel() + "' must be a valid boolean (true or false)");
                    }
                }
                builder.valueBoolean(bool);
            }
            case "DATE" -> {
                try {
                    LocalDate date = LocalDate.parse(String.valueOf(raw).trim());
                    builder.valueDate(date);
                } catch (DateTimeParseException e) {
                    throw new BadRequestException("Field '" + def.getLabel() + "' must be a valid ISO-8601 date (YYYY-MM-DD)");
                }
            }
            case "SINGLE_SELECT" -> {
                String selected = String.valueOf(raw).trim();
                boolean optionValid = def.getOptions() != null && def.getOptions().stream()
                        .anyMatch(opt -> opt.getId().equalsIgnoreCase(selected));
                if (!optionValid) {
                    throw new BadRequestException("Value '" + selected + "' is not a valid option for field '" + def.getLabel() + "'");
                }
                builder.valueText(selected);
            }
            default -> throw new BadRequestException("Unsupported field type: " + type);
        }

        return builder.build();
    }
}

