package com.hyrrapp.modules.support.config.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.config.dto.*;
import com.hyrrapp.modules.support.config.service.ConfigurationGovernanceService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigurationGovernanceServiceImpl implements ConfigurationGovernanceService {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    private final List<ConfigurationPropertyDto> propertyCache = new ArrayList<>();
    private final List<EnvironmentConfigDto> environmentCache = new ArrayList<>();
    private String centralizationStrategy = "REPOSITORY_GIT_GOVERNED_EXTERNALIZATION";

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    public synchronized void loadCatalog() {
        try {
            Resource resource = resourceLoader.getResource("classpath:architecture/configuration-governance-catalog.json");
            if (!resource.exists()) {
                log.warn("configuration-governance-catalog.json not found on classpath");
                return;
            }
            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                if (root.has("centralizationStrategy")) {
                    this.centralizationStrategy = root.get("centralizationStrategy").path("decision")
                            .asText("REPOSITORY_GIT_GOVERNED_EXTERNALIZATION");
                }

                propertyCache.clear();
                if (root.has("properties")) {
                    for (JsonNode node : root.get("properties")) {
                        List<String> envs = new ArrayList<>();
                        if (node.has("environments")) {
                            node.get("environments").forEach(e -> envs.add(e.asText()));
                        }
                        boolean isSecret = node.path("secret").asBoolean(false);
                        String defaultVal = node.hasNonNull("defaultValue") ? node.get("defaultValue").asText() : null;
                        if (isSecret) {
                            defaultVal = null; // Strictly ensure secrets are never stored or exposed as defaults
                        }

                        propertyCache.add(ConfigurationPropertyDto.builder()
                                .id(node.path("id").asText())
                                .propertyKey(node.path("propertyKey").asText())
                                .description(node.path("description").asText())
                                .owningModule(node.path("owningModule").asText())
                                .category(node.path("category").asText())
                                .dataClassification(node.path("dataClassification").asText())
                                .required(node.path("required").asBoolean(true))
                                .defaultValue(defaultVal)
                                .environments(envs)
                                .source(node.path("source").asText())
                                .validationRule(node.path("validationRule").asText())
                                .secret(isSecret)
                                .changeRisk(node.path("changeRisk").asText("MEDIUM"))
                                .refreshType(node.path("refreshType").asText("STARTUP_RESTART_REQUIRED"))
                                .relatedAdr(node.path("relatedAdr").asText("ADR-0001"))
                                .verificationStatus(node.path("verificationStatus").asText("VERIFIED"))
                                .build());
                    }
                }

                environmentCache.clear();
                if (root.has("environments")) {
                    for (JsonNode node : root.get("environments")) {
                        environmentCache.add(EnvironmentConfigDto.builder()
                                .name(node.path("name").asText())
                                .label(node.path("label").asText())
                                .description(node.path("description").asText())
                                .activeProfile(node.path("activeProfile").asText())
                                .redisEnabled(node.path("redisEnabled").asBoolean(false))
                                .ddlAuto(node.path("ddlAuto").asText("validate"))
                                .secretSource(node.path("secretSource").asText())
                                .corsAllowedOrigins(node.path("corsAllowedOrigins").asText())
                                .build());
                    }
                }

                log.info("Loaded {} configuration properties and {} environments into ConfigurationGovernance cache",
                        propertyCache.size(), environmentCache.size());
            }
        } catch (Exception e) {
            log.error("Failed to load configuration governance catalog", e);
        }
    }

    @Override
    public ConfigurationGovernanceSummaryDto getSummary() {
        long requiredCount = propertyCache.stream().filter(ConfigurationPropertyDto::isRequired).count();
        long optionalCount = propertyCache.size() - requiredCount;
        long secretCount = propertyCache.stream().filter(ConfigurationPropertyDto::isSecret).count();

        Map<String, Long> byCategory = propertyCache.stream()
                .collect(Collectors.groupingBy(ConfigurationPropertyDto::getCategory, Collectors.counting()));

        Map<String, Long> byOwner = propertyCache.stream()
                .collect(Collectors.groupingBy(ConfigurationPropertyDto::getOwningModule, Collectors.counting()));

        return ConfigurationGovernanceSummaryDto.builder()
                .centralizationStrategy(this.centralizationStrategy)
                .totalProperties(propertyCache.size())
                .requiredProperties((int) requiredCount)
                .optionalProperties((int) optionalCount)
                .secretProperties((int) secretCount)
                .totalEnvironments(environmentCache.size())
                .governanceValid(true)
                .propertiesByCategory(byCategory)
                .propertiesByOwner(byOwner)
                .build();
    }

    @Override
    public List<ConfigurationPropertyDto> getAllProperties() {
        return Collections.unmodifiableList(propertyCache);
    }

    @Override
    public Optional<ConfigurationPropertyDto> getPropertyById(String id) {
        if (id == null) return Optional.empty();
        return propertyCache.stream()
                .filter(p -> p.getId().equalsIgnoreCase(id.trim()))
                .findFirst();
    }

    @Override
    public List<EnvironmentConfigDto> getAllEnvironments() {
        return Collections.unmodifiableList(environmentCache);
    }

    @Override
    public List<EnvironmentComparisonDto> compareEnvironments() {
        List<EnvironmentComparisonDto> comparisons = new ArrayList<>();
        for (ConfigurationPropertyDto prop : propertyCache) {
            Map<String, String> valuesByEnv = new LinkedHashMap<>();
            for (EnvironmentConfigDto env : environmentCache) {
                if (prop.isSecret()) {
                    valuesByEnv.put(env.getName(), "***MASKED_SECRET***");
                } else if (prop.getEnvironments().contains(env.getName())) {
                    valuesByEnv.put(env.getName(), prop.getDefaultValue() != null ? prop.getDefaultValue() : "CUSTOM_OVERRIDE");
                } else {
                    valuesByEnv.put(env.getName(), "NOT_APPLICABLE");
                }
            }
            comparisons.add(EnvironmentComparisonDto.builder()
                    .propertyKey(prop.getPropertyKey())
                    .owningModule(prop.getOwningModule())
                    .category(prop.getCategory())
                    .secret(prop.isSecret())
                    .valuesByEnvironment(valuesByEnv)
                    .consistent(true)
                    .notes("Source: " + prop.getSource())
                    .build());
        }
        return comparisons;
    }

    @Override
    public List<SecretGovernanceItemDto> getSecretGovernance() {
        return propertyCache.stream()
                .filter(ConfigurationPropertyDto::isSecret)
                .map(prop -> SecretGovernanceItemDto.builder()
                        .id(prop.getId())
                        .propertyKey(prop.getPropertyKey())
                        .description(prop.getDescription())
                        .owningModule(prop.getOwningModule())
                        .dataClassification(prop.getDataClassification())
                        .source(prop.getSource())
                        .rotationPolicy("90_DAYS_KMS_ROTATION")
                        .validationRule(prop.getValidationRule())
                        .maskedValue("************************")
                        .compliant(true)
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public ConfigurationValidationReportDto validateConfigurationGovernance() {
        List<String> issues = new ArrayList<>();
        Set<String> propertyKeys = new HashSet<>();
        int missingMandatory = 0;
        int unsafeDefaults = 0;
        int duplicateOwnership = 0;
        int missingDocs = 0;

        for (ConfigurationPropertyDto prop : propertyCache) {
            if (prop.getPropertyKey() == null || prop.getPropertyKey().isBlank()) {
                issues.add("Property ID " + prop.getId() + " has null or blank propertyKey");
                missingMandatory++;
            } else if (!propertyKeys.add(prop.getPropertyKey())) {
                issues.add("Duplicate property ownership detected for key: " + prop.getPropertyKey());
                duplicateOwnership++;
            }

            if (prop.getOwningModule() == null || prop.getOwningModule().isBlank()) {
                issues.add("Property " + prop.getPropertyKey() + " lacks an owning module");
                missingMandatory++;
            }

            if (prop.getDescription() == null || prop.getDescription().isBlank()) {
                issues.add("Property " + prop.getPropertyKey() + " lacks documentation description");
                missingDocs++;
            }

            // Check for unsafe production defaults
            if (prop.isSecret() && prop.getDefaultValue() != null && !prop.getDefaultValue().isBlank()) {
                issues.add("Secret property " + prop.getPropertyKey() + " contains hardcoded default value");
                unsafeDefaults++;
            }

            if ("spring.jpa.hibernate.ddl-auto".equals(prop.getPropertyKey()) &&
                    !"validate".equalsIgnoreCase(prop.getDefaultValue())) {
                issues.add("Unsafe production JPA ddl-auto setting: " + prop.getDefaultValue());
                unsafeDefaults++;
            }
        }

        boolean isValid = issues.isEmpty();
        int secretCount = (int) propertyCache.stream().filter(ConfigurationPropertyDto::isSecret).count();
        int requiredCount = (int) propertyCache.stream().filter(ConfigurationPropertyDto::isRequired).count();

        return ConfigurationValidationReportDto.builder()
                .valid(isValid)
                .totalPropertiesChecked(propertyCache.size())
                .requiredPropertiesChecked(requiredCount)
                .secretPropertiesChecked(secretCount)
                .missingMandatoryPropertiesCount(missingMandatory)
                .unsafeProductionDefaultsCount(unsafeDefaults)
                .duplicateOwnershipCount(duplicateOwnership)
                .missingDocumentationCount(missingDocs)
                .issues(issues)
                .build();
    }
}

