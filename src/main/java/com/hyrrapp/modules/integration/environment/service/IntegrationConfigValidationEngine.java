package com.hyrrapp.modules.integration.environment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.AdapterConfigValidationResult;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.dto.ConfigFieldSchemaDto;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.ConfigValidationResultDto;
import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigValidationRecord;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.model.ValidationFinding;
import com.hyrrapp.modules.integration.environment.model.ValidationSeverity;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigValidationRecordRepository;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class IntegrationConfigValidationEngine {

    private final IntegrationAdapterRegistry adapterRegistry;
    private final IntegrationCredentialRepository credentialRepository;
    private final IntegrationConfigValidationRecordRepository validationRecordRepository;
    private final ObjectMapper objectMapper;

    public ConfigValidationResultDto validate(IntegrationEnvironment env,
                                              IntegrationInstance instance,
                                              IntegrationEnvironmentConfig config,
                                              String actorEmail) {
        List<ValidationFinding> findings = new ArrayList<>();
        Map<String, Object> configMap = parseConfigData(config.getConfigData());

        // 1. Instance Lifecycle Invariants
        if (IntegrationLifecycleState.DECOMMISSIONED.equals(instance.getStatus())) {
            findings.add(ValidationFinding.builder()
                    .field("instanceStatus")
                    .severity(ValidationSeverity.ERROR)
                    .ruleCode("INSTANCE_DECOMMISSIONED")
                    .message("Cannot configure or activate an integration instance that has been permanently decommissioned.")
                    .build());
        }

        // 2. Adapter Configuration Validation via Registered Provider Adapter
        Optional<IntegrationAdapter> adapterOpt = adapterRegistry.getAdapter(instance.getProviderId());
        if (adapterOpt.isPresent()) {
            IntegrationAdapter adapter = adapterOpt.get();
            try {
                AdapterConfigValidationResult adapterResult = adapter.validateConfiguration(configMap);
                if (!adapterResult.isValid()) {
                    if (adapterResult.getFieldErrors() != null) {
                        adapterResult.getFieldErrors().forEach((field, msg) -> findings.add(ValidationFinding.builder()
                                .field(field)
                                .severity(ValidationSeverity.ERROR)
                                .ruleCode("PROVIDER_SCHEMA_INVALID")
                                .message(msg)
                                .build()));
                    }
                    if (adapterResult.getErrors() != null) {
                        adapterResult.getErrors().forEach(err -> findings.add(ValidationFinding.builder()
                                .field("configuration")
                                .severity(ValidationSeverity.ERROR)
                                .ruleCode("PROVIDER_CONFIG_ERROR")
                                .message(err)
                                .build()));
                    }
                }
            } catch (Exception ex) {
                log.warn("Adapter config validation error for provider {}: {}", instance.getProviderId(), ex.getMessage());
                findings.add(ValidationFinding.builder()
                        .field("providerAdapter")
                        .severity(ValidationSeverity.WARNING)
                        .ruleCode("ADAPTER_EVALUATION_WARNING")
                        .message("Provider adapter returned warning during config inspection: " + ex.getMessage())
                        .build());
            }
        } else {
            findings.add(ValidationFinding.builder()
                    .field("providerId")
                    .severity(ValidationSeverity.WARNING)
                    .ruleCode("ADAPTER_NOT_REGISTERED")
                    .message("No active adapter registered for provider '" + instance.getProviderId() + "'. Configuration schema validation skipped.")
                    .build());
        }

        // 3. Credential Reference & Segregation Validation
        validateCredentials(env, instance, config, findings);

        // 4. Environment-Specific Policy Restrictions
        validateEnvironmentPolicies(env, configMap, findings);

        // 5. Determine Overall Validation Status
        ConfigValidationStatus status;
        boolean hasErrors = findings.stream().anyMatch(f -> ValidationSeverity.ERROR.equals(f.getSeverity()));
        boolean hasWarnings = findings.stream().anyMatch(f -> ValidationSeverity.WARNING.equals(f.getSeverity()));

        if (hasErrors) {
            status = findings.stream().anyMatch(f -> "INSTANCE_DECOMMISSIONED".equals(f.getRuleCode()) || "CROSS_ENV_CREDENTIAL_LEAK".equals(f.getRuleCode()))
                    ? ConfigValidationStatus.BLOCKED
                    : ConfigValidationStatus.INVALID;
        } else if (hasWarnings) {
            status = ConfigValidationStatus.WARNING;
        } else {
            status = ConfigValidationStatus.VALID;
        }

        String summary = generateSummary(status, findings);

        // 6. Record Structured Validation Audit Record
        String findingsJson = "[]";
        try {
            findingsJson = objectMapper.writeValueAsString(findings);
        } catch (Exception ignored) {}

        IntegrationConfigValidationRecord record = IntegrationConfigValidationRecord.builder()
                .configId(config.getId())
                .environmentId(env.getId())
                .instanceId(instance.getId())
                .result(status)
                .findingsJson(findingsJson)
                .errorSummary(summary)
                .validatedBy(actorEmail != null ? actorEmail : "SYSTEM")
                .validatedAt(LocalDateTime.now())
                .build();

        validationRecordRepository.save(record);

        return ConfigValidationResultDto.builder()
                .configId(config.getId())
                .environmentId(env.getId())
                .instanceId(instance.getId())
                .result(status)
                .summary(summary)
                .findings(findings)
                .validatedAt(record.getValidatedAt())
                .validatedBy(record.getValidatedBy())
                .build();
    }

    private void validateCredentials(IntegrationEnvironment env,
                                     IntegrationInstance instance,
                                     IntegrationEnvironmentConfig config,
                                     List<ValidationFinding> findings) {
        String credRef = config.getCredentialReference();
        boolean hasVaultCred = credentialRepository.findByInstanceId(instance.getId()).isPresent();

        if ((credRef == null || credRef.isBlank()) && !hasVaultCred) {
            findings.add(ValidationFinding.builder()
                    .field("credentialReference")
                    .severity(ValidationSeverity.WARNING)
                    .ruleCode("MISSING_CREDENTIAL")
                    .message("No vault credential reference or existing vault secret associated with this instance.")
                    .build());
            return;
        }

        // Credential Segregation checks
        if (credRef != null && !credRef.isBlank()) {
            String lower = credRef.toLowerCase();

            // Guard against using test/dev/mock credentials in Production
            if (env.isProduction() || EnvironmentType.PRODUCTION.equals(env.getEnvironmentType())) {
                if (lower.contains("dev") || lower.contains("test") || lower.contains("sandbox") || lower.contains("mock")) {
                    findings.add(ValidationFinding.builder()
                            .field("credentialReference")
                            .severity(ValidationSeverity.ERROR)
                            .ruleCode("CROSS_ENV_CREDENTIAL_LEAK")
                            .message("Production environment cannot reference development, sandbox, or test credentials ('" + credRef + "').")
                            .build());
                }
            } else {
                // Guard against referencing production credentials in Dev/Test/Staging
                if (lower.contains("prod") || lower.contains("production") || lower.contains("live")) {
                    findings.add(ValidationFinding.builder()
                            .field("credentialReference")
                            .severity(ValidationSeverity.ERROR)
                            .ruleCode("CROSS_ENV_CREDENTIAL_LEAK")
                            .message("Non-production environment cannot reference production secrets or live credentials ('" + credRef + "').")
                            .build());
                }
            }
        }
    }

    private void validateEnvironmentPolicies(IntegrationEnvironment env,
                                              Map<String, Object> configMap,
                                              List<ValidationFinding> findings) {
        if (configMap == null || configMap.isEmpty()) {
            return;
        }

        for (Map.Entry<String, Object> entry : configMap.entrySet()) {
            String key = entry.getKey().toLowerCase();
            Object value = entry.getValue();
            if (value instanceof String strVal) {
                String strLower = strVal.toLowerCase().trim();

                // 1. URL Protocol checks for Production
                if (env.isProduction() || EnvironmentType.PRODUCTION.equals(env.getEnvironmentType())) {
                    if (strLower.startsWith("http://")) {
                        findings.add(ValidationFinding.builder()
                                .field(entry.getKey())
                                .severity(ValidationSeverity.ERROR)
                                .ruleCode("INSECURE_HTTP_URL")
                                .message("Production integrations strictly require encrypted HTTPS endpoints. Insecure HTTP URL prohibited.")
                                .build());
                    }
                    if (strLower.contains("localhost") || strLower.contains("127.0.0.1") || strLower.contains("0.0.0.0")) {
                        findings.add(ValidationFinding.builder()
                                .field(entry.getKey())
                                .severity(ValidationSeverity.ERROR)
                                .ruleCode("LOCAL_HOST_PROHIBITED")
                                .message("Production environment cannot target localhost or loopback network addresses.")
                                .build());
                    }
                    if (strLower.contains("sandbox") || strLower.contains("dummy") || strLower.contains("mock")) {
                        findings.add(ValidationFinding.builder()
                                .field(entry.getKey())
                                .severity(ValidationSeverity.WARNING)
                                .ruleCode("SANDBOX_URL_IN_PROD")
                                .message("URL property appears to reference a sandbox/mock domain in a production environment.")
                                .build());
                    }
                }

                // 2. Secret leakage into non-secret config fields guard
                if (key.contains("secret") || key.contains("password") || key.contains("private_key") || key.contains("token")) {
                    if (!strVal.startsWith("***") && !strVal.startsWith("vault:")) {
                        findings.add(ValidationFinding.builder()
                                .field(entry.getKey())
                                .severity(ValidationSeverity.ERROR)
                                .ruleCode("SECRET_VALUE_EXPOSED")
                                .message("Raw secret detected in non-secret configuration data. Use the Credential Vault instead.")
                                .build());
                    }
                }
            }
        }
    }

    private String generateSummary(ConfigValidationStatus status, List<ValidationFinding> findings) {
        if (ConfigValidationStatus.VALID.equals(status)) {
            return "Configuration passed all schema, lifecycle, policy, and credential checks successfully.";
        }
        long errorCount = findings.stream().filter(f -> ValidationSeverity.ERROR.equals(f.getSeverity())).count();
        long warnCount = findings.stream().filter(f -> ValidationSeverity.WARNING.equals(f.getSeverity())).count();

        if (ConfigValidationStatus.BLOCKED.equals(status)) {
            return "Configuration activation blocked: " + errorCount + " critical policy violations detected.";
        }
        if (ConfigValidationStatus.INVALID.equals(status)) {
            return "Configuration validation failed with " + errorCount + " error(s) and " + warnCount + " warning(s).";
        }
        return "Configuration valid with " + warnCount + " non-blocking warning(s).";
    }

    private Map<String, Object> parseConfigData(String configData) {
        if (configData == null || configData.isBlank()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(configData, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return new HashMap<>();
        }
    }
}
