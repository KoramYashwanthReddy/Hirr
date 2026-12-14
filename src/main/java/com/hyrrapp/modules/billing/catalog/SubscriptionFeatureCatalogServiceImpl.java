package com.hyrrapp.modules.billing.catalog;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.catalog.dto.*;
import com.hyrrapp.modules.billing.metering.UsageMetricEntity;
import com.hyrrapp.modules.billing.metering.UsageMetricRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionFeatureCatalogServiceImpl implements SubscriptionFeatureCatalogService {

    private final FeatureCatalogEntryRepository catalogRepository;
    private final UsageMetricRepository usageMetricRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<FeatureCatalogDto> listFeatures(
            FeatureCategory category,
            FeatureAudience audience,
            FeatureClassification classification,
            FeatureStatus status,
            String searchTerm
    ) {
        String cleanSearch = StringUtils.hasText(searchTerm) ? searchTerm.trim().toLowerCase() : null;
        List<FeatureCatalogEntryEntity> entities = catalogRepository.findAllByOrderByCategoryAscDisplayNameAsc();
        return entities.stream()
                .filter(f -> category == null || f.getCategory() == category)
                .filter(f -> audience == null || f.getAudience() == audience || f.getAudience() == FeatureAudience.ALL)
                .filter(f -> classification == null || f.getClassification() == classification)
                .filter(f -> status == null || f.getStatus() == status)
                .filter(f -> cleanSearch == null
                        || (f.getFeatureKey() != null && f.getFeatureKey().toLowerCase().contains(cleanSearch))
                        || (f.getDisplayName() != null && f.getDisplayName().toLowerCase().contains(cleanSearch))
                        || (f.getDescription() != null && f.getDescription().toLowerCase().contains(cleanSearch)))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureCatalogDto getFeatureByKey(String featureKey) {
        if (!StringUtils.hasText(featureKey)) {
            throw new BadRequestException("Feature key must not be blank");
        }
        FeatureCatalogEntryEntity entity = catalogRepository.findByFeatureKey(featureKey.trim())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureCatalogEntry", "featureKey", featureKey));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(String featureKey) {
        if (!StringUtils.hasText(featureKey)) {
            return false;
        }
        return catalogRepository.existsByFeatureKey(featureKey.trim());
    }

    @Override
    @Transactional
    public FeatureCatalogDto registerOrUpdateFeature(FeatureRegistrationRequest request) {
        if (request == null) {
            throw new BadRequestException("Feature registration request cannot be null");
        }

        String featureKey = request.getFeatureKey().trim().toLowerCase();
        Optional<FeatureCatalogEntryEntity> existingOpt = catalogRepository.findByFeatureKey(featureKey);

        FeatureCatalogEntryEntity entity;
        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            // Guard mandatory platform capabilities from being demoted or disabled
            if (Boolean.TRUE.equals(entity.getIsMandatory())) {
                if (Boolean.FALSE.equals(request.getIsMandatory())) {
                    throw new BadRequestException("Cannot revoke mandatory status from critical platform capability: " + featureKey);
                }
                if (request.getStatus() == FeatureStatus.DISABLED) {
                    throw new BadRequestException("Cannot disable mandatory platform capability: " + featureKey);
                }
            }
        } else {
            entity = new FeatureCatalogEntryEntity();
            entity.setFeatureKey(featureKey);
            entity.setCreatedAt(LocalDateTime.now());
        }

        entity.setDisplayName(request.getDisplayName().trim());
        entity.setDescription(StringUtils.hasText(request.getDescription()) ? request.getDescription().trim() : null);
        entity.setCategory(request.getCategory());
        entity.setClassification(request.getClassification());
        entity.setEntitlementType(request.getEntitlementType());
        entity.setAudience(request.getAudience());

        // Validate JSON fields
        entity.setConfigSchemaJson(validateAndNormalizeJson(request.getConfigSchemaJson(), "configSchemaJson"));
        entity.setDefaultConfigJson(validateAndNormalizeJson(request.getDefaultConfigJson(), "defaultConfigJson"));
        entity.setSupportedPlansJson(validateAndNormalizeJson(request.getSupportedPlansJson(), "supportedPlansJson"));
        entity.setDependenciesJson(validateAndNormalizeJson(request.getDependenciesJson(), "dependenciesJson"));

        // Validate and normalize usage metric
        if (StringUtils.hasText(request.getUsageMetricKey())) {
            String metricKey = request.getUsageMetricKey().trim();
            if (!usageMetricRepository.existsByMetricKey(metricKey)) {
                log.warn("Usage metric '{}' referenced by feature '{}' does not currently exist in billing_usage_metrics",
                        metricKey, featureKey);
            }
            entity.setUsageMetricKey(metricKey);
        } else {
            entity.setUsageMetricKey(null);
        }

        // Mandatory platform checks
        if (request.getClassification() == FeatureClassification.MANDATORY_PLATFORM
                || request.getClassification() == FeatureClassification.SECURITY_CRITICAL) {
            entity.setIsMandatory(true);
        } else {
            entity.setIsMandatory(Boolean.TRUE.equals(request.getIsMandatory()));
        }

        entity.setSchemaVersion(request.getSchemaVersion() != null && request.getSchemaVersion() > 0 ? request.getSchemaVersion() : 1);
        entity.setStatus(request.getStatus() != null ? request.getStatus() : FeatureStatus.ACTIVE);
        entity.setUpdatedAt(LocalDateTime.now());

        // Check for self or circular dependency
        List<String> deps = parseDependencies(entity.getDependenciesJson());
        if (deps.contains(featureKey)) {
            throw new BadRequestException("Feature '" + featureKey + "' cannot depend on itself");
        }

        FeatureCatalogEntryEntity saved = catalogRepository.save(entity);
        log.info("Registered/updated feature catalog entry: {} (category={}, classification={})",
                saved.getFeatureKey(), saved.getCategory(), saved.getClassification());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public FeatureCatalogDto updateFeatureStatus(String featureKey, FeatureStatus newStatus) {
        if (!StringUtils.hasText(featureKey)) {
            throw new BadRequestException("Feature key is required");
        }
        if (newStatus == null) {
            throw new BadRequestException("New status is required");
        }

        FeatureCatalogEntryEntity entity = catalogRepository.findByFeatureKey(featureKey.trim())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureCatalogEntry", "featureKey", featureKey));

        if (Boolean.TRUE.equals(entity.getIsMandatory()) && newStatus == FeatureStatus.DISABLED) {
            throw new BadRequestException("Cannot disable mandatory platform capability: " + featureKey);
        }

        entity.setStatus(newStatus);
        entity.setUpdatedAt(LocalDateTime.now());
        FeatureCatalogEntryEntity saved = catalogRepository.save(entity);
        log.info("Updated status for feature '{}' to {}", featureKey, newStatus);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteFeature(String featureKey) {
        if (!StringUtils.hasText(featureKey)) {
            throw new BadRequestException("Feature key is required");
        }

        FeatureCatalogEntryEntity entity = catalogRepository.findByFeatureKey(featureKey.trim())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureCatalogEntry", "featureKey", featureKey));

        if (Boolean.TRUE.equals(entity.getIsMandatory())
                || entity.getClassification() == FeatureClassification.MANDATORY_PLATFORM
                || entity.getClassification() == FeatureClassification.SECURITY_CRITICAL) {
            throw new BadRequestException("Cannot delete mandatory platform or security capability: " + featureKey);
        }

        // Verify no other catalog entries depend on this feature
        List<FeatureCatalogEntryEntity> allFeatures = catalogRepository.findAll();
        List<String> dependentFeatures = new ArrayList<>();
        for (FeatureCatalogEntryEntity f : allFeatures) {
            if (!f.getFeatureKey().equals(featureKey)) {
                List<String> deps = parseDependencies(f.getDependenciesJson());
                if (deps.contains(featureKey)) {
                    dependentFeatures.add(f.getFeatureKey());
                }
            }
        }

        if (!dependentFeatures.isEmpty()) {
            throw new BadRequestException("Cannot delete feature '" + featureKey + "' because it is declared as a dependency by: " + dependentFeatures);
        }

        catalogRepository.delete(entity);
        log.info("Deleted feature catalog entry '{}'", featureKey);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureValidationResultDto validateFeatureConfiguration(String featureKey, String candidateConfigJson) {
        if (!StringUtils.hasText(featureKey)) {
            return FeatureValidationResultDto.failure(List.of("Feature key must not be blank"));
        }

        FeatureCatalogEntryEntity entity = catalogRepository.findByFeatureKey(featureKey.trim())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureCatalogEntry", "featureKey", featureKey));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (!StringUtils.hasText(candidateConfigJson)) {
            errors.add("Configuration JSON cannot be blank");
            return FeatureValidationResultDto.failure(errors);
        }

        JsonNode rootNode;
        try {
            rootNode = objectMapper.readTree(candidateConfigJson);
        } catch (Exception e) {
            errors.add("Invalid JSON format: " + e.getMessage());
            return FeatureValidationResultDto.failure(errors);
        }

        // Validate type constraints
        switch (entity.getEntitlementType()) {
            case BOOLEAN -> {
                if (rootNode.isBoolean()) {
                    // Valid primitive boolean
                } else if (rootNode.isObject() && rootNode.has("enabled") && rootNode.get("enabled").isBoolean()) {
                    // Valid {"enabled": true/false}
                } else {
                    errors.add("Expected boolean value or object with boolean 'enabled' field for BOOLEAN entitlement type");
                }
            }
            case NUMERIC_LIMIT -> {
                long limitValue = -1;
                boolean isUnlimited = false;

                if (rootNode.isIntegralNumber()) {
                    limitValue = rootNode.asLong();
                } else if (rootNode.isObject()) {
                    if (rootNode.has("isUnlimited") && rootNode.get("isUnlimited").asBoolean()) {
                        isUnlimited = true;
                    }
                    if (rootNode.has("limit") && rootNode.get("limit").isIntegralNumber()) {
                        limitValue = rootNode.get("limit").asLong();
                    } else if (!isUnlimited) {
                        errors.add("Numeric limit requires an integral 'limit' field or 'isUnlimited: true'");
                    }
                } else {
                    errors.add("Expected integer or object with 'limit' integer for NUMERIC_LIMIT entitlement type");
                }

                // Check schema constraints
                if (errors.isEmpty() && StringUtils.hasText(entity.getConfigSchemaJson())) {
                    try {
                        JsonNode schemaNode = objectMapper.readTree(entity.getConfigSchemaJson());
                        if (isUnlimited) {
                            if (schemaNode.has("allowUnlimited") && !schemaNode.get("allowUnlimited").asBoolean()) {
                                errors.add("Feature schema does not permit unlimited quota");
                            }
                        } else {
                            if (schemaNode.has("minimum") && limitValue < schemaNode.get("minimum").asLong()) {
                                errors.add("Configured limit " + limitValue + " is below schema minimum " + schemaNode.get("minimum").asLong());
                            }
                            if (schemaNode.has("maximum") && limitValue > schemaNode.get("maximum").asLong()) {
                                errors.add("Configured limit " + limitValue + " exceeds schema maximum " + schemaNode.get("maximum").asLong());
                            }
                        }
                    } catch (Exception e) {
                        log.warn("Could not parse config schema for feature {}: {}", featureKey, e.getMessage());
                    }
                }
            }
            case STRUCTURED_CONFIG -> {
                if (!rootNode.isObject()) {
                    errors.add("Expected JSON object for STRUCTURED_CONFIG entitlement type");
                } else if (StringUtils.hasText(entity.getConfigSchemaJson())) {
                    try {
                        JsonNode schemaNode = objectMapper.readTree(entity.getConfigSchemaJson());
                        if (schemaNode.has("properties")) {
                            JsonNode props = schemaNode.get("properties");
                            Iterator<String> fieldNames = props.fieldNames();
                            while (fieldNames.hasNext()) {
                                String fieldName = fieldNames.next();
                                JsonNode propDef = props.get(fieldName);
                                if (rootNode.has(fieldName)) {
                                    JsonNode actualVal = rootNode.get(fieldName);
                                    String expectedType = propDef.path("type").asText("string");
                                    if ("integer".equalsIgnoreCase(expectedType) && !actualVal.isIntegralNumber()) {
                                        errors.add("Field '" + fieldName + "' must be an integer");
                                    } else if ("string".equalsIgnoreCase(expectedType) && !actualVal.isTextual()) {
                                        errors.add("Field '" + fieldName + "' must be a string");
                                    } else if ("boolean".equalsIgnoreCase(expectedType) && !actualVal.isBoolean()) {
                                        errors.add("Field '" + fieldName + "' must be a boolean");
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        log.warn("Could not evaluate structured schema for feature {}: {}", featureKey, e.getMessage());
                    }
                }
            }
        }

        // Check declared dependencies
        List<String> deps = parseDependencies(entity.getDependenciesJson());
        for (String dep : deps) {
            if (!catalogRepository.existsByFeatureKey(dep)) {
                warnings.add("Required dependency feature '" + dep + "' is not present in the catalog");
            }
        }

        return FeatureValidationResultDto.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .warnings(warnings)
                .validatedConfigJson(rootNode.toString())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsageMetricDefinitionDto> listUsageMetrics() {
        return usageMetricRepository.findAll().stream().map(m -> UsageMetricDefinitionDto.builder()
                .metricKey(m.getMetricKey())
                .displayName(m.getDisplayName())
                .description(m.getDescription())
                .measurementUnit(m.getMeasurementUnit())
                .metricType(m.getMetricType() != null ? m.getMetricType().name() : "EVENT_COUNT")
                .aggregationMethod(m.getAggregationMethod() != null ? m.getAggregationMethod().name() : "SUM")
                .isBillable(m.getIsBillable())
                .isQuotaLimited(m.getIsQuotaLimited())
                .status(m.getStatus() != null ? m.getStatus().name() : "ACTIVE")
                .build()).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public UsageMetricDefinitionDto getUsageMetric(String metricKey) {
        if (!StringUtils.hasText(metricKey)) {
            throw new BadRequestException("Metric key must not be blank");
        }
        UsageMetricEntity m = usageMetricRepository.findByMetricKey(metricKey.trim())
                .orElseThrow(() -> new ResourceNotFoundException("UsageMetric", "metricKey", metricKey));
        return UsageMetricDefinitionDto.builder()
                .metricKey(m.getMetricKey())
                .displayName(m.getDisplayName())
                .description(m.getDescription())
                .measurementUnit(m.getMeasurementUnit())
                .metricType(m.getMetricType() != null ? m.getMetricType().name() : "EVENT_COUNT")
                .aggregationMethod(m.getAggregationMethod() != null ? m.getAggregationMethod().name() : "SUM")
                .isBillable(m.getIsBillable())
                .isQuotaLimited(m.getIsQuotaLimited())
                .status(m.getStatus() != null ? m.getStatus().name() : "ACTIVE")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RegistryDiagnosticsDto runDiagnostics() {
        List<FeatureCatalogEntryEntity> allFeatures = catalogRepository.findAll();
        List<UsageMetricEntity> allMetrics = usageMetricRepository.findAll();
        Set<String> existingMetricKeys = allMetrics.stream()
                .map(UsageMetricEntity::getMetricKey)
                .collect(Collectors.toSet());
        Set<String> featureKeySet = allFeatures.stream()
                .map(FeatureCatalogEntryEntity::getFeatureKey)
                .collect(Collectors.toSet());

        Map<String, Long> countByCategory = allFeatures.stream()
                .collect(Collectors.groupingBy(f -> f.getCategory().name(), Collectors.counting()));
        Map<String, Long> countByClassification = allFeatures.stream()
                .collect(Collectors.groupingBy(f -> f.getClassification().name(), Collectors.counting()));
        Map<String, Long> countByAudience = allFeatures.stream()
                .collect(Collectors.groupingBy(f -> f.getAudience().name(), Collectors.counting()));

        long mandatoryCount = allFeatures.stream()
                .filter(f -> Boolean.TRUE.equals(f.getIsMandatory()))
                .count();

        List<String> missingDeps = new ArrayList<>();
        List<String> missingMetrics = new ArrayList<>();
        Map<String, List<String>> adjList = new HashMap<>();

        for (FeatureCatalogEntryEntity f : allFeatures) {
            String key = f.getFeatureKey();
            List<String> deps = parseDependencies(f.getDependenciesJson());
            adjList.put(key, deps);

            for (String dep : deps) {
                if (!featureKeySet.contains(dep)) {
                    missingDeps.add("Feature '" + key + "' depends on missing feature '" + dep + "'");
                }
            }

            if (StringUtils.hasText(f.getUsageMetricKey()) && !existingMetricKeys.contains(f.getUsageMetricKey())) {
                missingMetrics.add("Feature '" + key + "' references missing usage metric '" + f.getUsageMetricKey() + "'");
            }
        }

        // Cycle detection in graph
        List<String> circularDeps = detectCycles(adjList);

        boolean healthy = missingDeps.isEmpty() && circularDeps.isEmpty() && missingMetrics.isEmpty();

        return RegistryDiagnosticsDto.builder()
                .totalFeatures(allFeatures.size())
                .countByCategory(countByCategory)
                .countByClassification(countByClassification)
                .countByAudience(countByAudience)
                .mandatoryFeatureCount(mandatoryCount)
                .missingDependencies(missingDeps)
                .circularDependencies(circularDeps)
                .missingMetrics(missingMetrics)
                .healthy(healthy)
                .build();
    }

    private List<String> detectCycles(Map<String, List<String>> graph) {
        List<String> cycles = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Set<String> recStack = new HashSet<>();

        for (String node : graph.keySet()) {
            findCyclesDfs(node, graph, visited, recStack, new ArrayList<>(), cycles);
        }
        return cycles;
    }

    private void findCyclesDfs(
            String current,
            Map<String, List<String>> graph,
            Set<String> visited,
            Set<String> recStack,
            List<String> path,
            List<String> cycles
    ) {
        if (recStack.contains(current)) {
            int cycleStart = path.indexOf(current);
            if (cycleStart >= 0) {
                List<String> cyclePath = new ArrayList<>(path.subList(cycleStart, path.size()));
                cyclePath.add(current);
                cycles.add("Cycle detected: " + String.join(" -> ", cyclePath));
            }
            return;
        }

        if (visited.contains(current)) {
            return;
        }

        visited.add(current);
        recStack.add(current);
        path.add(current);

        List<String> neighbors = graph.getOrDefault(current, Collections.emptyList());
        for (String neighbor : neighbors) {
            findCyclesDfs(neighbor, graph, visited, recStack, path, cycles);
        }

        recStack.remove(current);
        path.remove(path.size() - 1);
    }

    private FeatureCatalogDto mapToDto(FeatureCatalogEntryEntity entity) {
        List<String> deps = parseDependencies(entity.getDependenciesJson());
        String metricName = null;
        String metricUnit = null;

        if (StringUtils.hasText(entity.getUsageMetricKey())) {
            Optional<UsageMetricEntity> metricOpt = usageMetricRepository.findByMetricKey(entity.getUsageMetricKey());
            if (metricOpt.isPresent()) {
                metricName = metricOpt.get().getDisplayName();
                metricUnit = metricOpt.get().getMeasurementUnit();
            }
        }

        return FeatureCatalogDto.builder()
                .id(entity.getId())
                .featureKey(entity.getFeatureKey())
                .displayName(entity.getDisplayName())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .classification(entity.getClassification())
                .entitlementType(entity.getEntitlementType())
                .audience(entity.getAudience())
                .configSchemaJson(entity.getConfigSchemaJson())
                .defaultConfigJson(entity.getDefaultConfigJson())
                .supportedPlansJson(entity.getSupportedPlansJson())
                .dependenciesJson(entity.getDependenciesJson())
                .dependencies(deps)
                .usageMetricKey(entity.getUsageMetricKey())
                .usageMetricDisplayName(metricName)
                .usageMetricUnit(metricUnit)
                .isMandatory(entity.getIsMandatory())
                .schemaVersion(entity.getSchemaVersion())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private List<String> parseDependencies(String dependenciesJson) {
        if (!StringUtils.hasText(dependenciesJson)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(dependenciesJson, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.debug("Could not parse dependencies JSON '{}': {}", dependenciesJson, e.getMessage());
            return Collections.emptyList();
        }
    }

    private String validateAndNormalizeJson(String json, String fieldName) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json.trim());
            return node.toString();
        } catch (Exception e) {
            throw new BadRequestException("Invalid JSON for field '" + fieldName + "': " + e.getMessage());
        }
    }
}

