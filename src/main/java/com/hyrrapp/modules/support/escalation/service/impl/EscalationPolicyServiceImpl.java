package com.hyrrapp.modules.support.escalation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.escalation.dto.*;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyScope;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyStatus;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class EscalationPolicyServiceImpl implements EscalationPolicyService {

    private final Map<String, EscalationPolicyDto> policyMap = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/escalation-routing-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    Map<String, Object> root = objectMapper.readValue(is, new TypeReference<>() {});
                    Object seededObj = root.get("seededPolicies");
                    if (seededObj instanceof List<?> list) {
                        for (Object item : list) {
                            EscalationPolicyDto policy = objectMapper.convertValue(item, EscalationPolicyDto.class);
                            if (policy.getCreatedAt() == null) policy.setCreatedAt(Instant.now());
                            if (policy.getUpdatedAt() == null) policy.setUpdatedAt(Instant.now());
                            policyMap.put(policy.getId(), policy);
                        }
                    }
                    log.info("Initialized EscalationPolicyService with {} policies from catalog", policyMap.size());
                }
            }
        } catch (Exception e) {
            log.warn("Could not load seeded escalation policies from catalog: {}", e.getMessage());
        }
    }

    @Override
    public synchronized EscalationPolicyDto createPolicy(CreateEscalationPolicyRequest request, String actor) {
        if (request == null) {
            throw new IllegalArgumentException("CreateEscalationPolicyRequest cannot be null");
        }

        String policyId = "ESC-POL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();
        String actorName = actor != null ? actor : "SYSTEM";

        List<EscalationLevelDto> levels = new ArrayList<>();
        if (request.getLevels() != null) {
            for (int i = 0; i < request.getLevels().size(); i++) {
                EscalationLevelDto lvl = request.getLevels().get(i);
                levels.add(lvl.toBuilder()
                        .id("ESCL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .policyId(policyId)
                        .levelNumber(lvl.getLevelNumber() > 0 ? lvl.getLevelNumber() : i + 1)
                        .createdAt(now)
                        .build());
            }
        }
        levels.sort(Comparator.comparingInt(EscalationLevelDto::getLevelNumber));

        EscalationPolicyDto policy = EscalationPolicyDto.builder()
                .id(policyId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .scope(request.getScope())
                .companyId(request.getCompanyId())
                .status(SlaPolicyStatus.DRAFT)
                .version(1)
                .matchingPriorities(request.getMatchingPriorities() != null ? new ArrayList<>(request.getMatchingPriorities()) : new ArrayList<>())
                .matchingSeverities(request.getMatchingSeverities() != null ? new ArrayList<>(request.getMatchingSeverities()) : new ArrayList<>())
                .matchingCategories(request.getMatchingCategories() != null ? new ArrayList<>(request.getMatchingCategories()) : new ArrayList<>())
                .matchingTriggerTypes(request.getMatchingTriggerTypes() != null ? new ArrayList<>(request.getMatchingTriggerTypes()) : new ArrayList<>())
                .levels(levels)
                .createdBy(actorName)
                .updatedBy(actorName)
                .createdAt(now)
                .updatedAt(now)
                .build();

        policyMap.put(policy.getId(), policy);
        log.info("Created escalation policy {} ({}) in DRAFT status by {}", policy.getId(), policy.getName(), actorName);
        return policy;
    }

    @Override
    public synchronized EscalationPolicyDto updatePolicy(String policyId, UpdateEscalationPolicyRequest request, String actor) {
        if (policyId == null) throw new IllegalArgumentException("Policy ID is required");
        EscalationPolicyDto existing = policyMap.get(policyId);
        if (existing == null) {
            throw new NoSuchElementException("Escalation policy not found: " + policyId);
        }

        Instant now = Instant.now();
        String actorName = actor != null ? actor : "SYSTEM";

        List<EscalationLevelDto> levels = new ArrayList<>();
        if (request.getLevels() != null) {
            for (int i = 0; i < request.getLevels().size(); i++) {
                EscalationLevelDto lvl = request.getLevels().get(i);
                levels.add(lvl.toBuilder()
                        .id(lvl.getId() != null ? lvl.getId() : "ESCL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .policyId(policyId)
                        .levelNumber(lvl.getLevelNumber() > 0 ? lvl.getLevelNumber() : i + 1)
                        .createdAt(lvl.getCreatedAt() != null ? lvl.getCreatedAt() : now)
                        .build());
            }
        }
        levels.sort(Comparator.comparingInt(EscalationLevelDto::getLevelNumber));

        EscalationPolicyDto updated = existing.toBuilder()
                .name(request.getName().trim())
                .description(request.getDescription())
                .scope(request.getScope())
                .companyId(request.getCompanyId())
                .version(existing.getVersion() + 1)
                .matchingPriorities(request.getMatchingPriorities() != null ? new ArrayList<>(request.getMatchingPriorities()) : new ArrayList<>())
                .matchingSeverities(request.getMatchingSeverities() != null ? new ArrayList<>(request.getMatchingSeverities()) : new ArrayList<>())
                .matchingCategories(request.getMatchingCategories() != null ? new ArrayList<>(request.getMatchingCategories()) : new ArrayList<>())
                .matchingTriggerTypes(request.getMatchingTriggerTypes() != null ? new ArrayList<>(request.getMatchingTriggerTypes()) : new ArrayList<>())
                .levels(levels)
                .updatedBy(actorName)
                .updatedAt(now)
                .build();

        policyMap.put(policyId, updated);
        log.info("Updated escalation policy {} to version {} by {}", policyId, updated.getVersion(), actorName);
        return updated;
    }

    @Override
    public Optional<EscalationPolicyDto> getPolicyById(String policyId) {
        if (policyId == null) return Optional.empty();
        return Optional.ofNullable(policyMap.get(policyId));
    }

    @Override
    public List<EscalationPolicyDto> listPolicies(SlaPolicyScope scope, SlaPolicyStatus status, String companyId) {
        return policyMap.values().stream()
                .filter(p -> scope == null || p.getScope() == scope)
                .filter(p -> status == null || p.getStatus() == status)
                .filter(p -> companyId == null || (p.getCompanyId() != null && p.getCompanyId().equalsIgnoreCase(companyId)))
                .sorted(Comparator.comparing(EscalationPolicyDto::getName))
                .collect(Collectors.toList());
    }

    @Override
    public EscalationPolicyValidationResultDto validatePolicy(String policyId) {
        if (policyId == null) {
            return EscalationPolicyValidationResultDto.builder()
                    .valid(false)
                    .validationErrors(List.of("Policy ID is required"))
                    .build();
        }

        EscalationPolicyDto policy = policyMap.get(policyId);
        if (policy == null) {
            return EscalationPolicyValidationResultDto.builder()
                    .valid(false)
                    .policyId(policyId)
                    .validationErrors(List.of("Escalation policy not found"))
                    .build();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (policy.getName() == null || policy.getName().isBlank()) {
            errors.add("Policy name is required");
        }
        if (policy.getScope() == SlaPolicyScope.TENANT && (policy.getCompanyId() == null || policy.getCompanyId().isBlank())) {
            errors.add("Company ID is required for TENANT scoped escalation policy");
        }

        if (policy.getLevels() == null || policy.getLevels().isEmpty()) {
            errors.add("Policy must have at least one escalation level configured");
        } else {
            Set<Integer> levelNumbers = new HashSet<>();
            for (EscalationLevelDto lvl : policy.getLevels()) {
                if (lvl.getLevelNumber() <= 0) {
                    errors.add("Level number must be greater than zero: " + lvl.getName());
                }
                if (!levelNumbers.add(lvl.getLevelNumber())) {
                    errors.add("Duplicate level number detected: " + lvl.getLevelNumber());
                }
                if (lvl.getTargetType() == null) {
                    errors.add("Target type is required for level " + lvl.getLevelNumber());
                }
                if (lvl.getTargetId() == null || lvl.getTargetId().isBlank()) {
                    errors.add("Target ID is required for level " + lvl.getLevelNumber());
                }
                if (lvl.isRequiresAcknowledgement() && lvl.getAcknowledgementTimeoutMinutes() <= 0) {
                    warnings.add("Level " + lvl.getLevelNumber() + " requires acknowledgement but timeout is set to 0 minutes");
                }
            }
        }

        return EscalationPolicyValidationResultDto.builder()
                .valid(errors.isEmpty())
                .policyId(policyId)
                .validationErrors(errors)
                .warnings(warnings)
                .build();
    }

    @Override
    public synchronized EscalationPolicyDto activatePolicy(String policyId, String actor) {
        EscalationPolicyDto policy = policyMap.get(policyId);
        if (policy == null) throw new NoSuchElementException("Escalation policy not found: " + policyId);

        EscalationPolicyValidationResultDto validation = validatePolicy(policyId);
        if (!validation.isValid()) {
            throw new IllegalStateException("Cannot activate invalid escalation policy: " + String.join(", ", validation.getValidationErrors()));
        }

        Instant now = Instant.now();
        EscalationPolicyDto activated = policy.toBuilder()
                .status(SlaPolicyStatus.ACTIVE)
                .updatedBy(actor != null ? actor : "SYSTEM")
                .updatedAt(now)
                .build();
        policyMap.put(policyId, activated);
        log.info("Activated escalation policy {} by {}", policyId, actor);
        return activated;
    }

    @Override
    public synchronized EscalationPolicyDto deactivatePolicy(String policyId, String actor) {
        EscalationPolicyDto policy = policyMap.get(policyId);
        if (policy == null) throw new NoSuchElementException("Escalation policy not found: " + policyId);

        Instant now = Instant.now();
        EscalationPolicyDto deactivated = policy.toBuilder()
                .status(SlaPolicyStatus.INACTIVE)
                .updatedBy(actor != null ? actor : "SYSTEM")
                .updatedAt(now)
                .build();
        policyMap.put(policyId, deactivated);
        log.info("Deactivated escalation policy {} by {}", policyId, actor);
        return deactivated;
    }

    @Override
    public Optional<EscalationPolicyDto> resolveApplicablePolicy(String priority, String severity, String category,
                                                                 EscalationTriggerType triggerType, String companyId) {
        List<EscalationPolicyDto> activePolicies = policyMap.values().stream()
                .filter(p -> p.getStatus() == SlaPolicyStatus.ACTIVE)
                .collect(Collectors.toList());

        // 1. Tenant-specific policies take highest precedence
        if (companyId != null && !companyId.isBlank()) {
            Optional<EscalationPolicyDto> tenantMatch = activePolicies.stream()
                    .filter(p -> p.getScope() == SlaPolicyScope.TENANT && companyId.equalsIgnoreCase(p.getCompanyId()))
                    .filter(p -> matchesConditions(p, priority, severity, category, triggerType))
                    .findFirst();
            if (tenantMatch.isPresent()) {
                return tenantMatch;
            }
        }

        // 2. Global specific policies
        Optional<EscalationPolicyDto> globalMatch = activePolicies.stream()
                .filter(p -> p.getScope() == SlaPolicyScope.GLOBAL)
                .filter(p -> matchesConditions(p, priority, severity, category, triggerType))
                .findFirst();
        if (globalMatch.isPresent()) {
            return globalMatch;
        }

        // 3. Fallback to default policy
        return activePolicies.stream()
                .filter(p -> "ESC-POL-GLOBAL-DEFAULT".equalsIgnoreCase(p.getId()))
                .findFirst();
    }

    private boolean matchesConditions(EscalationPolicyDto policy, String priority, String severity, String category, EscalationTriggerType triggerType) {
        if (priority != null && !policy.getMatchingPriorities().isEmpty()) {
            if (!policy.getMatchingPriorities().stream().anyMatch(priority::equalsIgnoreCase)) {
                return false;
            }
        }
        if (severity != null && !policy.getMatchingSeverities().isEmpty()) {
            if (!policy.getMatchingSeverities().stream().anyMatch(severity::equalsIgnoreCase)) {
                return false;
            }
        }
        if (category != null && !policy.getMatchingCategories().isEmpty()) {
            if (!policy.getMatchingCategories().stream().anyMatch(category::equalsIgnoreCase)) {
                return false;
            }
        }
        if (triggerType != null && !policy.getMatchingTriggerTypes().isEmpty()) {
            if (!policy.getMatchingTriggerTypes().contains(triggerType)) {
                return false;
            }
        }
        return true;
    }
}

