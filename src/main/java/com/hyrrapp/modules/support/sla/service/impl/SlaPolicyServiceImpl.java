package com.hyrrapp.modules.support.sla.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.support.sla.dto.*;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SlaPolicyServiceImpl implements SlaPolicyService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/sla-policy-rules-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, SlaPolicyDto> policyMap = new ConcurrentHashMap<>();
    private final Map<String, List<SlaPolicyVersionDto>> versionMap = new ConcurrentHashMap<>();
    private final Map<String, TicketSlaAssignmentDto> assignmentMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("SLA catalog not found at {}, using fallback defaults", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);
                JsonNode seedNode = root.path("seedPolicies");
                if (seedNode.isArray()) {
                    for (JsonNode item : seedNode) {
                        String id = item.path("id").asText();
                        String name = item.path("name").asText();
                        String desc = item.path("description").asText();
                        SlaPolicyStatus status = SlaPolicyStatus.valueOf(item.path("status").asText("ACTIVE"));
                        SlaPolicyScope scope = SlaPolicyScope.valueOf(item.path("scope").asText("GLOBAL"));
                        String tenantId = item.hasNonNull("tenantId") ? item.path("tenantId").asText() : null;
                        int version = item.path("version").asInt(1);
                        boolean isDefault = item.path("isDefault").asBoolean(false);

                        SlaMatchingConditionsDto conditions = new SlaMatchingConditionsDto();
                        JsonNode condNode = item.path("matchingConditions");
                        if (condNode.isObject()) {
                            if (condNode.has("priorities")) condNode.path("priorities").forEach(p -> conditions.getPriorities().add(p.asText()));
                            if (condNode.has("severities")) condNode.path("severities").forEach(s -> conditions.getSeverities().add(s.asText()));
                            if (condNode.has("categoryCodes")) condNode.path("categoryCodes").forEach(c -> conditions.getCategoryCodes().add(c.asText()));
                            if (condNode.has("channels")) condNode.path("channels").forEach(ch -> conditions.getChannels().add(ch.asText()));
                            if (condNode.has("companyIds")) condNode.path("companyIds").forEach(cp -> conditions.getCompanyIds().add(cp.asText()));
                        }

                        List<SlaCommitmentDto> commitments = new ArrayList<>();
                        JsonNode commNode = item.path("commitments");
                        if (commNode.isArray()) {
                            for (JsonNode c : commNode) {
                                commitments.add(SlaCommitmentDto.builder()
                                        .commitmentType(SlaCommitmentType.valueOf(c.path("commitmentType").asText()))
                                        .targetMinutes(c.path("targetMinutes").asLong(60))
                                        .businessHoursOnly(c.path("businessHoursOnly").asBoolean(true))
                                        .build());
                            }
                        }

                        SlaPolicyDto dto = SlaPolicyDto.builder()
                                .id(id)
                                .name(name)
                                .description(desc)
                                .status(status)
                                .scope(scope)
                                .tenantId(tenantId)
                                .version(version)
                                .isDefault(isDefault)
                                .matchingConditions(conditions)
                                .commitments(commitments)
                                .createdAt(Instant.now().minusSeconds(86400))
                                .updatedAt(Instant.now().minusSeconds(86400))
                                .activatedAt(status == SlaPolicyStatus.ACTIVE ? Instant.now().minusSeconds(86400) : null)
                                .createdBy("SYSTEM_ADMIN")
                                .build();

                        policyMap.put(id, dto);

                        // Record initial snapshot
                        versionMap.computeIfAbsent(id, k -> new ArrayList<>()).add(SlaPolicyVersionDto.builder()
                                .id("SLA-VER-" + id + "-1")
                                .policyId(id)
                                .versionNumber(1)
                                .snapshotJson(objectMapper.writeValueAsString(dto))
                                .changedBy("SYSTEM_ADMIN")
                                .changeReason("Initial policy deployment")
                                .createdAt(Instant.now().minusSeconds(86400))
                                .build());
                    }
                }
                log.info("Initialized SlaPolicyService with {} policies from catalog", policyMap.size());
            }
        } catch (Exception e) {
            log.error("Failed to load SLA catalog from {}, using fallback defaults", CATALOG_RESOURCE, e);
            initFallback();
        }
    }

    private void initFallback() {
        SlaPolicyDto defGlobal = SlaPolicyDto.builder()
                .id("SLA-POL-GLOBAL-DEF")
                .name("Standard Global Baseline SLA")
                .description("Default SLA policy for standard support tickets")
                .status(SlaPolicyStatus.ACTIVE)
                .scope(SlaPolicyScope.GLOBAL)
                .version(1)
                .isDefault(true)
                .matchingConditions(new SlaMatchingConditionsDto())
                .commitments(List.of(
                        new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 240, true),
                        new SlaCommitmentDto(SlaCommitmentType.RESOLUTION, 1440, true)
                ))
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .activatedAt(Instant.now())
                .createdBy("SYSTEM_ADMIN")
                .build();
        policyMap.put(defGlobal.getId(), defGlobal);
    }

    @Override
    public List<SlaPolicyDto> listPolicies(SlaPolicyStatus status, SlaPolicyScope scope, String tenantId, int page, int size) {
        return policyMap.values().stream()
                .filter(p -> status == null || p.getStatus() == status)
                .filter(p -> scope == null || p.getScope() == scope)
                .filter(p -> tenantId == null || tenantId.isBlank() ||
                        (p.getTenantId() != null && p.getTenantId().equalsIgnoreCase(tenantId)))
                .sorted(Comparator.comparing(SlaPolicyDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .skip((long) Math.max(0, page) * Math.max(1, size))
                .limit(Math.max(1, size))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<SlaPolicyDto> getPolicyById(String policyId) {
        if (policyId == null || policyId.isBlank()) return Optional.empty();
        return Optional.ofNullable(policyMap.get(policyId));
    }

    @Override
    public SlaPolicyDto createPolicy(CreateSlaPolicyRequest request, String actor) {
        if (request == null) throw new IllegalArgumentException("CreateSlaPolicyRequest cannot be null");
        validatePolicyRequest(request.getName(), request.getScope(), request.getTenantId(), request.getCommitments());

        String id = "SLA-POL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SlaPolicyDto dto = SlaPolicyDto.builder()
                .id(id)
                .name(request.getName().trim())
                .description(request.getDescription())
                .status(SlaPolicyStatus.DRAFT)
                .scope(request.getScope() != null ? request.getScope() : SlaPolicyScope.GLOBAL)
                .tenantId(request.getScope() == SlaPolicyScope.TENANT ? request.getTenantId() : null)
                .version(1)
                .isDefault(request.isDefault())
                .matchingConditions(request.getMatchingConditions() != null ? request.getMatchingConditions() : new SlaMatchingConditionsDto())
                .commitments(request.getCommitments() != null ? new ArrayList<>(request.getCommitments()) : new ArrayList<>())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .createdBy(actor != null ? actor : "SUPPORT_ADMIN")
                .build();

        policyMap.put(id, dto);
        recordVersionSnapshot(dto, actor, "Initial policy draft created");
        log.info("Created SLA policy {} ({}) in DRAFT status by {}", id, dto.getName(), actor);
        return dto;
    }

    @Override
    public SlaPolicyDto updatePolicy(String policyId, UpdateSlaPolicyRequest request, String actor) {
        SlaPolicyDto existing = policyMap.get(policyId);
        if (existing == null) {
            throw new IllegalArgumentException("SLA policy not found: " + policyId);
        }
        if (existing.getStatus() == SlaPolicyStatus.ARCHIVED) {
            throw new InvalidSlaPolicyException("Cannot update an archived SLA policy: " + policyId);
        }

        validatePolicyRequest(request.getName(), existing.getScope(), existing.getTenantId(), request.getCommitments());

        synchronized (existing) {
            int newVersion = existing.getVersion() + 1;
            existing.setName(request.getName().trim());
            existing.setDescription(request.getDescription());
            existing.setDefault(request.isDefault());
            if (request.getMatchingConditions() != null) {
                existing.setMatchingConditions(request.getMatchingConditions());
            }
            if (request.getCommitments() != null) {
                existing.setCommitments(new ArrayList<>(request.getCommitments()));
            }
            existing.setVersion(newVersion);
            existing.setUpdatedAt(Instant.now());
            existing.setLastUpdatedBy(actor != null ? actor : "SUPPORT_ADMIN");

            String reason = (request.getChangeReason() != null && !request.getChangeReason().isBlank()) ?
                    request.getChangeReason() : "Policy updated to version " + newVersion;
            recordVersionSnapshot(existing, actor, reason);

            log.info("Updated SLA policy {} to version {} by {}. Reason: {}", policyId, newVersion, actor, reason);
            return existing;
        }
    }

    @Override
    public SlaPolicyValidationResultDto validatePolicy(String policyId) {
        SlaPolicyDto policy = policyMap.get(policyId);
        if (policy == null) {
            return SlaPolicyValidationResultDto.builder()
                    .valid(false)
                    .errors(List.of("SLA policy not found: " + policyId))
                    .build();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (policy.getName() == null || policy.getName().isBlank()) {
            errors.add("Policy name is required");
        }
        if (policy.getScope() == SlaPolicyScope.TENANT && (policy.getTenantId() == null || policy.getTenantId().isBlank())) {
            errors.add("Tenant-scoped policy must specify a valid tenantId");
        }
        if (policy.getCommitments() == null || policy.getCommitments().isEmpty()) {
            errors.add("Policy must define at least one service commitment (e.g. FIRST_RESPONSE, RESOLUTION)");
        } else {
            Set<SlaCommitmentType> typesSeen = new HashSet<>();
            for (SlaCommitmentDto commitment : policy.getCommitments()) {
                try {
                    commitment.validate();
                    if (!typesSeen.add(commitment.getCommitmentType())) {
                        errors.add("Duplicate commitment type configured: " + commitment.getCommitmentType());
                    }
                } catch (IllegalArgumentException e) {
                    errors.add("Invalid commitment: " + e.getMessage());
                }
            }
        }

        // Check for conflict with other active policies
        if (policy.isDefault()) {
            boolean existingActiveDefault = policyMap.values().stream()
                    .filter(p -> !p.getId().equals(policy.getId()))
                    .filter(p -> p.getStatus() == SlaPolicyStatus.ACTIVE)
                    .filter(p -> p.getScope() == policy.getScope())
                    .filter(p -> Objects.equals(p.getTenantId(), policy.getTenantId()))
                    .anyMatch(SlaPolicyDto::isDefault);
            if (existingActiveDefault) {
                warnings.add("Another active default policy exists for scope " + policy.getScope() +
                        (policy.getTenantId() != null ? " (" + policy.getTenantId() + ")" : "") +
                        ". Activating this policy will replace the active default.");
            }
        }

        return SlaPolicyValidationResultDto.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .warnings(warnings)
                .build();
    }

    @Override
    public SlaPolicyDto activatePolicy(String policyId, String actor) {
        SlaPolicyDto policy = policyMap.get(policyId);
        if (policy == null) {
            throw new IllegalArgumentException("SLA policy not found: " + policyId);
        }

        synchronized (policy) {
            if (!policy.getStatus().canTransitionTo(SlaPolicyStatus.ACTIVE)) {
                throw new InvalidSlaPolicyException("Cannot activate policy from status " + policy.getStatus());
            }

            SlaPolicyValidationResultDto validation = validatePolicy(policyId);
            if (!validation.isValid()) {
                throw new InvalidSlaPolicyException("Cannot activate invalid policy: " + String.join(", ", validation.getErrors()));
            }

            // If this is default, demote existing active default for same scope & tenant
            if (policy.isDefault()) {
                policyMap.values().stream()
                        .filter(p -> !p.getId().equals(policy.getId()))
                        .filter(p -> p.getStatus() == SlaPolicyStatus.ACTIVE)
                        .filter(p -> p.getScope() == policy.getScope())
                        .filter(p -> Objects.equals(p.getTenantId(), policy.getTenantId()))
                        .filter(SlaPolicyDto::isDefault)
                        .forEach(p -> {
                            p.setDefault(false);
                            log.info("Demoted previous default policy {} upon activation of {}", p.getId(), policy.getId());
                        });
            }

            policy.setStatus(SlaPolicyStatus.ACTIVE);
            policy.setActivatedAt(Instant.now());
            policy.setUpdatedAt(Instant.now());
            policy.setLastUpdatedBy(actor != null ? actor : "SUPPORT_ADMIN");

            log.info("Activated SLA policy {} ({}) by {}", policyId, policy.getName(), actor);
            return policy;
        }
    }

    @Override
    public SlaPolicyDto deactivatePolicy(String policyId, String actor) {
        SlaPolicyDto policy = policyMap.get(policyId);
        if (policy == null) {
            throw new IllegalArgumentException("SLA policy not found: " + policyId);
        }

        synchronized (policy) {
            if (!policy.getStatus().canTransitionTo(SlaPolicyStatus.INACTIVE)) {
                throw new InvalidSlaPolicyException("Cannot deactivate policy from status " + policy.getStatus());
            }

            policy.setStatus(SlaPolicyStatus.INACTIVE);
            policy.setDeactivatedAt(Instant.now());
            policy.setUpdatedAt(Instant.now());
            policy.setLastUpdatedBy(actor != null ? actor : "SUPPORT_ADMIN");

            log.info("Deactivated SLA policy {} by {}", policyId, actor);
            return policy;
        }
    }

    @Override
    public List<SlaPolicyVersionDto> getPolicyVersions(String policyId) {
        return versionMap.getOrDefault(policyId, Collections.emptyList()).stream()
                .sorted(Comparator.comparingInt(SlaPolicyVersionDto::getVersionNumber).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public SlaPolicyResolutionResultDto resolvePolicy(SlaPolicyResolutionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SlaPolicyResolutionRequest cannot be null");
        }

        String companyId = request.getCompanyId();
        String priority = request.getPriority();
        String severity = request.getSeverity();
        String category = request.getCategoryCode();
        String channel = request.getChannel();

        List<SlaPolicyDto> activePolicies = policyMap.values().stream()
                .filter(p -> p.getStatus() == SlaPolicyStatus.ACTIVE)
                .collect(Collectors.toList());

        // 1. Check Tenant-specific non-default matching policies
        if (companyId != null && !companyId.isBlank()) {
            List<SlaPolicyDto> tenantMatches = activePolicies.stream()
                    .filter(p -> p.getScope() == SlaPolicyScope.TENANT)
                    .filter(p -> companyId.equalsIgnoreCase(p.getTenantId()))
                    .filter(p -> !p.isDefault())
                    .filter(p -> p.getMatchingConditions().matches(priority, severity, category, channel, companyId))
                    .collect(Collectors.toList());

            if (!tenantMatches.isEmpty()) {
                return selectBestMatchOrAmbiguity(tenantMatches, "Tenant-specific rule match for " + companyId);
            }
        }

        // 2. Check Global non-default matching policies
        List<SlaPolicyDto> globalMatches = activePolicies.stream()
                .filter(p -> p.getScope() == SlaPolicyScope.GLOBAL)
                .filter(p -> !p.isDefault())
                .filter(p -> p.getMatchingConditions().matches(priority, severity, category, channel, companyId))
                .collect(Collectors.toList());

        if (!globalMatches.isEmpty()) {
            return selectBestMatchOrAmbiguity(globalMatches, "Global specific rule match");
        }

        // 3. Tenant Default Policy
        if (companyId != null && !companyId.isBlank()) {
            Optional<SlaPolicyDto> tenantDefault = activePolicies.stream()
                    .filter(p -> p.getScope() == SlaPolicyScope.TENANT)
                    .filter(p -> companyId.equalsIgnoreCase(p.getTenantId()))
                    .filter(SlaPolicyDto::isDefault)
                    .findFirst();

            if (tenantDefault.isPresent()) {
                SlaPolicyDto p = tenantDefault.get();
                return SlaPolicyResolutionResultDto.builder()
                        .outcome(SlaResolutionOutcome.DEFAULT_APPLIED)
                        .matchedPolicy(p)
                        .policyVersion(p.getVersion())
                        .resolutionRationale("Designated tenant default SLA policy applied for " + companyId)
                        .evaluatedAt(Instant.now())
                        .build();
            }
        }

        // 4. Global Default Policy
        Optional<SlaPolicyDto> globalDefault = activePolicies.stream()
                .filter(p -> p.getScope() == SlaPolicyScope.GLOBAL)
                .filter(SlaPolicyDto::isDefault)
                .findFirst();

        if (globalDefault.isPresent()) {
            SlaPolicyDto p = globalDefault.get();
            return SlaPolicyResolutionResultDto.builder()
                    .outcome(SlaResolutionOutcome.DEFAULT_APPLIED)
                    .matchedPolicy(p)
                    .policyVersion(p.getVersion())
                    .resolutionRationale("Designated global baseline SLA policy applied")
                    .evaluatedAt(Instant.now())
                    .build();
        }

        // 5. No Applicable Policy
        return SlaPolicyResolutionResultDto.builder()
                .outcome(SlaResolutionOutcome.NO_APPLICABLE_POLICY)
                .matchedPolicy(null)
                .policyVersion(null)
                .resolutionRationale("No active matching or default SLA policy configured")
                .evaluatedAt(Instant.now())
                .build();
    }

    private SlaPolicyResolutionResultDto selectBestMatchOrAmbiguity(List<SlaPolicyDto> candidates, String tierRationale) {
        // Sort by specificity descending
        candidates.sort((a, b) -> Integer.compare(
                b.getMatchingConditions().calculateSpecificity(),
                a.getMatchingConditions().calculateSpecificity()
        ));

        int highestSpecificity = candidates.get(0).getMatchingConditions().calculateSpecificity();
        List<SlaPolicyDto> best = candidates.stream()
                .filter(p -> p.getMatchingConditions().calculateSpecificity() == highestSpecificity)
                .collect(Collectors.toList());

        if (best.size() > 1) {
            String conflictNames = best.stream().map(SlaPolicyDto::getName).collect(Collectors.joining(", "));
            log.warn("Ambiguous SLA policy conflict detected among active policies: {}", conflictNames);
            return SlaPolicyResolutionResultDto.builder()
                    .outcome(SlaResolutionOutcome.AMBIGUOUS_MATCH)
                    .matchedPolicy(null)
                    .policyVersion(null)
                    .resolutionRationale("Ambiguous matching policies with identical specificity: " + conflictNames)
                    .evaluatedAt(Instant.now())
                    .build();
        }

        SlaPolicyDto winner = best.get(0);
        return SlaPolicyResolutionResultDto.builder()
                .outcome(SlaResolutionOutcome.MATCHED)
                .matchedPolicy(winner)
                .policyVersion(winner.getVersion())
                .resolutionRationale(tierRationale + ": Matched policy '" + winner.getName() + "' (specificity " + highestSpecificity + ")")
                .evaluatedAt(Instant.now())
                .build();
    }

    @Override
    public Optional<TicketSlaAssignmentDto> getTicketSlaAssignment(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) return Optional.empty();
        return Optional.ofNullable(assignmentMap.get(ticketReference));
    }

    @Override
    public TicketSlaAssignmentDto assignSlaToTicket(String ticketReference, SlaPolicyResolutionRequest context) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("ticketReference is required for SLA assignment");
        }
        if (context == null) {
            context = SlaPolicyResolutionRequest.builder().ticketReference(ticketReference).build();
        }

        SlaPolicyResolutionResultDto resolution = resolvePolicy(context);
        SlaPolicyDto policy = resolution.getMatchedPolicy();

        String policyId = policy != null ? policy.getId() : "UNASSIGNED";
        int version = resolution.getPolicyVersion() != null ? resolution.getPolicyVersion() : 0;
        String policyName = policy != null ? policy.getName() : "None";
        List<SlaCommitmentDto> commitments = policy != null ? new ArrayList<>(policy.getCommitments()) : Collections.emptyList();

        TicketSlaAssignmentDto assignment = TicketSlaAssignmentDto.builder()
                .id("SLA-ASG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .ticketReference(ticketReference)
                .policyId(policyId)
                .policyVersion(version)
                .policyName(policyName)
                .resolvedAt(Instant.now())
                .outcome(resolution.getOutcome())
                .resolutionRationale(resolution.getResolutionRationale())
                .commitments(commitments)
                .build();

        assignmentMap.put(ticketReference, assignment);
        log.info("Assigned SLA policy {} (v{}) to ticket {} with outcome {}", policyId, version, ticketReference, resolution.getOutcome());
        return assignment;
    }

    private void validatePolicyRequest(String name, SlaPolicyScope scope, String tenantId, List<SlaCommitmentDto> commitments) {
        if (name == null || name.trim().isBlank()) {
            throw new InvalidSlaPolicyException("Policy name is required");
        }
        if (scope == SlaPolicyScope.TENANT && (tenantId == null || tenantId.trim().isBlank())) {
            throw new InvalidSlaPolicyException("Tenant-scoped policy must specify a tenantId");
        }
        if (commitments != null) {
            Set<SlaCommitmentType> typesSeen = new HashSet<>();
            for (SlaCommitmentDto c : commitments) {
                c.validate();
                if (!typesSeen.add(c.getCommitmentType())) {
                    throw new InvalidSlaPolicyException("Duplicate commitment type: " + c.getCommitmentType());
                }
            }
        }
    }

    private void recordVersionSnapshot(SlaPolicyDto policy, String actor, String reason) {
        try {
            String snapshot = objectMapper.writeValueAsString(policy);
            versionMap.computeIfAbsent(policy.getId(), k -> new ArrayList<>()).add(SlaPolicyVersionDto.builder()
                    .id("SLA-VER-" + policy.getId() + "-" + policy.getVersion())
                    .policyId(policy.getId())
                    .versionNumber(policy.getVersion())
                    .snapshotJson(snapshot)
                    .changedBy(actor != null ? actor : "SUPPORT_ADMIN")
                    .changeReason(reason)
                    .createdAt(Instant.now())
                    .build());
        } catch (Exception e) {
            log.error("Failed to record version snapshot for policy {}", policy.getId(), e);
        }
    }
}

