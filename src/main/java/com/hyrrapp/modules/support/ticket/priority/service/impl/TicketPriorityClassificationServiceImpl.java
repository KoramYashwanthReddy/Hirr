package com.hyrrapp.modules.support.ticket.priority.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.priority.dto.*;
import com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TicketPriorityClassificationServiceImpl implements TicketPriorityClassificationService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/ticket-priority-severity-impact-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, PriorityDefinitionDto> prioritiesByCode = new ConcurrentHashMap<>();
    private final Map<String, SeverityDefinitionDto> severitiesByCode = new ConcurrentHashMap<>();
    private final Map<String, UrgencyDefinitionDto> urgenciesByCode = new ConcurrentHashMap<>();
    private final Map<String, ImpactDefinitionDto> impactsByCode = new ConcurrentHashMap<>();
    private final List<PriorityMatrixRuleDto> matrixRules = Collections.synchronizedList(new ArrayList<>());
    private final List<String> securityInvariants = Collections.synchronizedList(new ArrayList<>());

    private final AtomicLong priorityIdSeq = new AtomicLong(100);
    private final AtomicLong severityIdSeq = new AtomicLong(100);
    private final AtomicLong urgencyIdSeq = new AtomicLong(100);
    private final AtomicLong impactIdSeq = new AtomicLong(100);

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Priority classification catalog not found at {}, initializing defaults", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                prioritiesByCode.clear();
                if (root.has("priorities")) {
                    root.path("priorities").forEach(p -> {
                        PriorityDefinitionDto dto = PriorityDefinitionDto.builder()
                                .id(p.path("id").asLong())
                                .code(p.path("code").asText().toUpperCase())
                                .name(p.path("name").asText())
                                .description(p.path("description").asText())
                                .rankOrder(p.path("rankOrder").asInt())
                                .isActive(p.path("isActive").asBoolean(true))
                                .displayColor(p.path("displayColor").asText("#64748b"))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        prioritiesByCode.put(dto.getCode(), dto);
                    });
                }

                severitiesByCode.clear();
                if (root.has("severities")) {
                    root.path("severities").forEach(s -> {
                        SeverityDefinitionDto dto = SeverityDefinitionDto.builder()
                                .id(s.path("id").asLong())
                                .code(s.path("code").asText().toUpperCase())
                                .name(s.path("name").asText())
                                .description(s.path("description").asText())
                                .rankOrder(s.path("rankOrder").asInt())
                                .isActive(s.path("isActive").asBoolean(true))
                                .displayColor(s.path("displayColor").asText("#64748b"))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        severitiesByCode.put(dto.getCode(), dto);
                    });
                }

                urgenciesByCode.clear();
                if (root.has("urgencies")) {
                    root.path("urgencies").forEach(u -> {
                        UrgencyDefinitionDto dto = UrgencyDefinitionDto.builder()
                                .id(u.path("id").asLong())
                                .code(u.path("code").asText().toUpperCase())
                                .name(u.path("name").asText())
                                .description(u.path("description").asText())
                                .rankOrder(u.path("rankOrder").asInt())
                                .isActive(u.path("isActive").asBoolean(true))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        urgenciesByCode.put(dto.getCode(), dto);
                    });
                }

                impactsByCode.clear();
                if (root.has("impacts")) {
                    root.path("impacts").forEach(i -> {
                        ImpactDefinitionDto dto = ImpactDefinitionDto.builder()
                                .id(i.path("id").asLong())
                                .code(i.path("code").asText().toUpperCase())
                                .name(i.path("name").asText())
                                .description(i.path("description").asText())
                                .scopeLevel(i.path("scopeLevel").asText("USER"))
                                .rankOrder(i.path("rankOrder").asInt())
                                .isActive(i.path("isActive").asBoolean(true))
                                .requiresAdminOverride(i.path("requiresAdminOverride").asBoolean(false))
                                .customerSelectable(i.path("customerSelectable").asBoolean(true))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        impactsByCode.put(dto.getCode(), dto);
                    });
                }

                matrixRules.clear();
                if (root.has("matrixRules")) {
                    long ruleId = 1;
                    for (JsonNode r : root.path("matrixRules")) {
                        PriorityMatrixRuleDto rule = PriorityMatrixRuleDto.builder()
                                .id(ruleId++)
                                .ruleKey(r.path("ruleKey").asText())
                                .severityCode(r.path("severityCode").asText())
                                .urgencyCode(r.path("urgencyCode").asText())
                                .impactCode(r.hasNonNull("impactCode") ? r.path("impactCode").asText() : null)
                                .recommendedPriorityCode(r.path("recommendedPriorityCode").asText())
                                .description(r.path("description").asText())
                                .isActive(r.path("isActive").asBoolean(true))
                                .build();
                        matrixRules.add(rule);
                    }
                }

                securityInvariants.clear();
                if (root.has("securityInvariants")) {
                    root.path("securityInvariants").forEach(inv -> securityInvariants.add(inv.asText()));
                }

                log.info("Loaded {} priorities, {} severities, {} urgencies, {} impacts, {} matrix rules from catalog",
                        prioritiesByCode.size(), severitiesByCode.size(), urgenciesByCode.size(),
                        impactsByCode.size(), matrixRules.size());
            }
        } catch (Exception e) {
            log.error("Failed to load priority classification catalog: {}", e.getMessage(), e);
            initFallback();
        }
    }

    private void initFallback() {
        prioritiesByCode.clear();
        prioritiesByCode.put("CRITICAL", new PriorityDefinitionDto(1L, "CRITICAL", "Critical Priority", "Catastrophic failure", 1, true, "#ef4444", Instant.now(), Instant.now()));
        prioritiesByCode.put("URGENT", new PriorityDefinitionDto(2L, "URGENT", "Urgent Priority", "Severe degradation", 2, true, "#f97316", Instant.now(), Instant.now()));
        prioritiesByCode.put("HIGH", new PriorityDefinitionDto(3L, "HIGH", "High Priority", "Major impairment", 3, true, "#eab308", Instant.now(), Instant.now()));
        prioritiesByCode.put("NORMAL", new PriorityDefinitionDto(4L, "NORMAL", "Normal Priority", "Standard defect", 4, true, "#3b82f6", Instant.now(), Instant.now()));
        prioritiesByCode.put("LOW", new PriorityDefinitionDto(5L, "LOW", "Low Priority", "Minor issue", 5, true, "#64748b", Instant.now(), Instant.now()));

        severitiesByCode.clear();
        severitiesByCode.put("SEV_1", new SeverityDefinitionDto(1L, "SEV_1", "Catastrophic (SEV-1)", "Outage or security exploit", 1, true, "#ef4444", Instant.now(), Instant.now()));
        severitiesByCode.put("SEV_2", new SeverityDefinitionDto(2L, "SEV_2", "Major (SEV-2)", "Core function blocked", 2, true, "#f97316", Instant.now(), Instant.now()));
        severitiesByCode.put("SEV_3", new SeverityDefinitionDto(3L, "SEV_3", "Moderate (SEV-3)", "Workaround available", 3, true, "#eab308", Instant.now(), Instant.now()));
        severitiesByCode.put("SEV_4", new SeverityDefinitionDto(4L, "SEV_4", "Minor (SEV-4)", "Cosmetic bug", 4, true, "#64748b", Instant.now(), Instant.now()));

        urgenciesByCode.clear();
        urgenciesByCode.put("CRITICAL", new UrgencyDefinitionDto(1L, "CRITICAL", "Critical / Immediate", "Immediate action needed", 1, true, Instant.now(), Instant.now()));
        urgenciesByCode.put("HIGH", new UrgencyDefinitionDto(2L, "HIGH", "High Urgency", "Expedited response", 2, true, Instant.now(), Instant.now()));
        urgenciesByCode.put("MEDIUM", new UrgencyDefinitionDto(3L, "MEDIUM", "Medium Urgency", "Regular turnaround", 3, true, Instant.now(), Instant.now()));
        urgenciesByCode.put("LOW", new UrgencyDefinitionDto(4L, "LOW", "Low Urgency", "Can safely wait", 4, true, Instant.now(), Instant.now()));

        impactsByCode.clear();
        impactsByCode.put("PLATFORM_WIDE", new ImpactDefinitionDto(1L, "PLATFORM_WIDE", "Platform Wide", "Multi-tenant system impact", "PLATFORM", 1, true, true, false, Instant.now(), Instant.now()));
        impactsByCode.put("MULTIPLE_COMPANIES", new ImpactDefinitionDto(2L, "MULTIPLE_COMPANIES", "Multiple Companies", "Cross-tenant disruption", "COMPANY", 2, true, true, false, Instant.now(), Instant.now()));
        impactsByCode.put("SINGLE_COMPANY", new ImpactDefinitionDto(3L, "SINGLE_COMPANY", "Entire Company", "Single tenant organization", "COMPANY", 3, true, false, true, Instant.now(), Instant.now()));
        impactsByCode.put("MULTIPLE_USERS", new ImpactDefinitionDto(4L, "MULTIPLE_USERS", "Multiple Users", "Multiple team members", "USER", 4, true, false, true, Instant.now(), Instant.now()));
        impactsByCode.put("INDIVIDUAL_USER", new ImpactDefinitionDto(5L, "INDIVIDUAL_USER", "Individual User", "Single user", "USER", 5, true, false, true, Instant.now(), Instant.now()));
    }

    @Override
    public PriorityClassificationSummaryDto getSummary() {
        return PriorityClassificationSummaryDto.builder()
                .totalPriorities(prioritiesByCode.size())
                .totalSeverities(severitiesByCode.size())
                .totalUrgencies(urgenciesByCode.size())
                .totalImpacts(impactsByCode.size())
                .totalMatrixRules(matrixRules.size())
                .matrixRules(new ArrayList<>(matrixRules))
                .securityInvariants(new ArrayList<>(securityInvariants))
                .build();
    }

    @Override
    public ClassificationOptionsDto getOptions(boolean isSupportAgent) {
        List<PriorityDefinitionDto> priorities;
        List<SeverityDefinitionDto> severities;
        List<UrgencyDefinitionDto> urgencies;
        List<ImpactDefinitionDto> impacts;

        if (isSupportAgent) {
            priorities = getPriorities().stream().filter(PriorityDefinitionDto::isActive).collect(Collectors.toList());
            severities = getSeverities().stream().filter(SeverityDefinitionDto::isActive).collect(Collectors.toList());
            urgencies = getUrgencies().stream().filter(UrgencyDefinitionDto::isActive).collect(Collectors.toList());
            impacts = getImpacts().stream().filter(ImpactDefinitionDto::isActive).collect(Collectors.toList());
        } else {
            // Customers: cannot assign operational severity directly.
            // Priority is constrained to NORMAL or standard request.
            priorities = getPriorities().stream()
                    .filter(PriorityDefinitionDto::isActive)
                    .filter(p -> p.getRankOrder() >= 4) // Only NORMAL, LOW visible to customer as default options
                    .collect(Collectors.toList());
            severities = Collections.emptyList();
            urgencies = getUrgencies().stream().filter(UrgencyDefinitionDto::isActive).collect(Collectors.toList());
            impacts = getImpacts().stream()
                    .filter(ImpactDefinitionDto::isActive)
                    .filter(ImpactDefinitionDto::isCustomerSelectable)
                    .collect(Collectors.toList());
        }

        return ClassificationOptionsDto.builder()
                .priorities(priorities)
                .severities(severities)
                .urgencies(urgencies)
                .impacts(impacts)
                .build();
    }

    @Override
    public List<PriorityDefinitionDto> getPriorities() {
        return prioritiesByCode.values().stream()
                .sorted(Comparator.comparingInt(PriorityDefinitionDto::getRankOrder))
                .collect(Collectors.toList());
    }

    @Override
    public List<SeverityDefinitionDto> getSeverities() {
        return severitiesByCode.values().stream()
                .sorted(Comparator.comparingInt(SeverityDefinitionDto::getRankOrder))
                .collect(Collectors.toList());
    }

    @Override
    public List<UrgencyDefinitionDto> getUrgencies() {
        return urgenciesByCode.values().stream()
                .sorted(Comparator.comparingInt(UrgencyDefinitionDto::getRankOrder))
                .collect(Collectors.toList());
    }

    @Override
    public List<ImpactDefinitionDto> getImpacts() {
        return impactsByCode.values().stream()
                .sorted(Comparator.comparingInt(ImpactDefinitionDto::getRankOrder))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<PriorityDefinitionDto> getPriorityByCode(String code) {
        if (code == null) return Optional.empty();
        return Optional.ofNullable(prioritiesByCode.get(code.trim().toUpperCase()));
    }

    @Override
    public Optional<SeverityDefinitionDto> getSeverityByCode(String code) {
        if (code == null) return Optional.empty();
        return Optional.ofNullable(severitiesByCode.get(code.trim().toUpperCase()));
    }

    @Override
    public Optional<UrgencyDefinitionDto> getUrgencyByCode(String code) {
        if (code == null) return Optional.empty();
        return Optional.ofNullable(urgenciesByCode.get(code.trim().toUpperCase()));
    }

    @Override
    public Optional<ImpactDefinitionDto> getImpactByCode(String code) {
        if (code == null) return Optional.empty();
        return Optional.ofNullable(impactsByCode.get(code.trim().toUpperCase()));
    }

    @Override
    public PriorityRecommendationResultDto recommendPriority(String severityCode, String urgencyCode, String impactCode) {
        String normSev = severityCode != null ? severityCode.trim().toUpperCase() : "SEV_3";
        String normUrg = urgencyCode != null ? urgencyCode.trim().toUpperCase() : "MEDIUM";
        String normImp = impactCode != null ? impactCode.trim().toUpperCase() : "INDIVIDUAL_USER";

        // Validate existence
        if (!severitiesByCode.containsKey(normSev)) {
            throw new BadRequestException("Unknown severity code: " + severityCode);
        }
        if (!urgenciesByCode.containsKey(normUrg)) {
            throw new BadRequestException("Unknown urgency code: " + urgencyCode);
        }
        if (!impactsByCode.containsKey(normImp)) {
            throw new BadRequestException("Unknown impact code: " + impactCode);
        }

        // Deterministic rule evaluation
        PriorityMatrixRuleDto matchedRule = matrixRules.stream()
                .filter(PriorityMatrixRuleDto::isActive)
                .filter(r -> r.getSeverityCode().equalsIgnoreCase(normSev) && r.getUrgencyCode().equalsIgnoreCase(normUrg))
                .findFirst()
                .orElse(null);

        String recommended = matchedRule != null ? matchedRule.getRecommendedPriorityCode() : "NORMAL";
        String explanation = matchedRule != null ? matchedRule.getDescription() : "Default fallback recommendation";

        // Impact level modifier evaluation:
        // PLATFORM_WIDE impact escalates to minimum URGENT or CRITICAL
        if ("PLATFORM_WIDE".equalsIgnoreCase(normImp)) {
            if ("LOW".equalsIgnoreCase(recommended) || "NORMAL".equalsIgnoreCase(recommended) || "HIGH".equalsIgnoreCase(recommended)) {
                recommended = "CRITICAL";
                explanation += " [Escalated to CRITICAL due to PLATFORM_WIDE systemic impact]";
            }
        } else if ("MULTIPLE_COMPANIES".equalsIgnoreCase(normImp)) {
            if ("LOW".equalsIgnoreCase(recommended) || "NORMAL".equalsIgnoreCase(recommended)) {
                recommended = "URGENT";
                explanation += " [Escalated to URGENT due to MULTIPLE_COMPANIES cross-tenant disruption]";
            }
        }

        return PriorityRecommendationResultDto.builder()
                .recommendedPriority(recommended)
                .severityCode(normSev)
                .urgencyCode(normUrg)
                .impactCode(normImp)
                .matchedRuleKey(matchedRule != null ? matchedRule.getRuleKey() : "FALLBACK")
                .explanation(explanation)
                .build();
    }

    @Override
    public void validateClassificationValues(String priority, String severity, String urgency, String customerImpact, boolean isSupportAgent) {
        if (priority != null && !priority.isBlank()) {
            String code = priority.trim().toUpperCase();
            PriorityDefinitionDto p = prioritiesByCode.get(code);
            if (p == null) {
                throw new BadRequestException("Invalid priority code: " + priority);
            }
            if (!p.isActive()) {
                throw new BadRequestException("Priority " + priority + " is inactive and cannot be assigned");
            }
            if (!isSupportAgent && p.getRankOrder() < 4) { // 1=CRITICAL, 2=URGENT, 3=HIGH
                throw new BadRequestException("Unauthorized attempt to assign high/critical operational priority " + priority);
            }
        }

        if (severity != null && !severity.isBlank()) {
            if (!isSupportAgent) {
                throw new BadRequestException("Customers cannot set authoritative defect severity");
            }
            String code = severity.trim().toUpperCase();
            SeverityDefinitionDto s = severitiesByCode.get(code);
            if (s == null) {
                throw new BadRequestException("Invalid severity code: " + severity);
            }
            if (!s.isActive()) {
                throw new BadRequestException("Severity " + severity + " is inactive and cannot be assigned");
            }
        }

        if (urgency != null && !urgency.isBlank()) {
            String code = urgency.trim().toUpperCase();
            UrgencyDefinitionDto u = urgenciesByCode.get(code);
            if (u == null) {
                throw new BadRequestException("Invalid urgency code: " + urgency);
            }
            if (!u.isActive()) {
                throw new BadRequestException("Urgency " + urgency + " is inactive and cannot be assigned");
            }
        }

        if (customerImpact != null && !customerImpact.isBlank()) {
            String code = customerImpact.trim().toUpperCase();
            ImpactDefinitionDto i = impactsByCode.get(code);
            if (i == null) {
                throw new BadRequestException("Invalid customer impact code: " + customerImpact);
            }
            if (!i.isActive()) {
                throw new BadRequestException("Customer impact " + customerImpact + " is inactive and cannot be assigned");
            }
            if (i.isRequiresAdminOverride() && !isSupportAgent) {
                throw new BadRequestException("Impact scope " + customerImpact + " requires authorized support agent verification");
            }
        }
    }

    @Override
    public void validateCustomerReportedValues(String customerReportedUrgency, String customerReportedImpact, String companyId) {
        if (customerReportedUrgency != null && !customerReportedUrgency.isBlank()) {
            String code = customerReportedUrgency.trim().toUpperCase();
            UrgencyDefinitionDto u = urgenciesByCode.get(code);
            if (u == null || !u.isActive()) {
                throw new BadRequestException("Invalid or inactive customer-reported urgency: " + customerReportedUrgency);
            }
        }

        if (customerReportedImpact != null && !customerReportedImpact.isBlank()) {
            String code = customerReportedImpact.trim().toUpperCase();
            ImpactDefinitionDto i = impactsByCode.get(code);
            if (i == null || !i.isActive()) {
                throw new BadRequestException("Invalid or inactive customer-reported impact: " + customerReportedImpact);
            }
            if (!i.isCustomerSelectable()) {
                throw new BadRequestException("Impact " + customerReportedImpact + " cannot be self-reported by customers");
            }
            if ("SINGLE_COMPANY".equalsIgnoreCase(code) && (companyId == null || companyId.isBlank())) {
                throw new BadRequestException("Entire company impact can only be reported with a verified company scope");
            }
        }
    }

    @Override
    public PriorityDefinitionDto createPriority(CreateClassificationDefinitionRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (prioritiesByCode.containsKey(code)) {
            throw new BadRequestException("Priority with code " + code + " already exists");
        }

        PriorityDefinitionDto dto = PriorityDefinitionDto.builder()
                .id(priorityIdSeq.incrementAndGet())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .rankOrder(request.getRankOrder())
                .isActive(request.isActive())
                .displayColor(request.getDisplayColor() != null ? request.getDisplayColor() : "#64748b")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        prioritiesByCode.put(code, dto);
        log.info("Created support ticket priority {} ({})", dto.getName(), dto.getCode());
        return dto;
    }

    @Override
    public SeverityDefinitionDto createSeverity(CreateClassificationDefinitionRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (severitiesByCode.containsKey(code)) {
            throw new BadRequestException("Severity with code " + code + " already exists");
        }

        SeverityDefinitionDto dto = SeverityDefinitionDto.builder()
                .id(severityIdSeq.incrementAndGet())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .rankOrder(request.getRankOrder())
                .isActive(request.isActive())
                .displayColor(request.getDisplayColor() != null ? request.getDisplayColor() : "#64748b")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        severitiesByCode.put(code, dto);
        log.info("Created support ticket severity {} ({})", dto.getName(), dto.getCode());
        return dto;
    }

    @Override
    public UrgencyDefinitionDto createUrgency(CreateClassificationDefinitionRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (urgenciesByCode.containsKey(code)) {
            throw new BadRequestException("Urgency with code " + code + " already exists");
        }

        UrgencyDefinitionDto dto = UrgencyDefinitionDto.builder()
                .id(urgencyIdSeq.incrementAndGet())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .rankOrder(request.getRankOrder())
                .isActive(request.isActive())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        urgenciesByCode.put(code, dto);
        log.info("Created support ticket urgency {} ({})", dto.getName(), dto.getCode());
        return dto;
    }

    @Override
    public ImpactDefinitionDto createImpact(CreateClassificationDefinitionRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (impactsByCode.containsKey(code)) {
            throw new BadRequestException("Customer impact with code " + code + " already exists");
        }

        ImpactDefinitionDto dto = ImpactDefinitionDto.builder()
                .id(impactIdSeq.incrementAndGet())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .scopeLevel(request.getScopeLevel() != null ? request.getScopeLevel().toUpperCase() : "USER")
                .rankOrder(request.getRankOrder())
                .isActive(request.isActive())
                .requiresAdminOverride(request.isRequiresAdminOverride())
                .customerSelectable(request.isCustomerSelectable())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        impactsByCode.put(code, dto);
        log.info("Created support ticket customer impact {} ({})", dto.getName(), dto.getCode());
        return dto;
    }

    @Override
    public void toggleActiveStatus(String dimension, String code, boolean active) {
        if (dimension == null || code == null) {
            throw new BadRequestException("Dimension and code are required");
        }
        String dim = dimension.trim().toUpperCase();
        String c = code.trim().toUpperCase();

        switch (dim) {
            case "PRIORITY" -> {
                PriorityDefinitionDto p = prioritiesByCode.get(c);
                if (p == null) throw new ResourceNotFoundException("Priority", "code", c);
                p.setActive(active);
                p.setUpdatedAt(Instant.now());
                log.info("Updated priority {} active status to {}", c, active);
            }
            case "SEVERITY" -> {
                SeverityDefinitionDto s = severitiesByCode.get(c);
                if (s == null) throw new ResourceNotFoundException("Severity", "code", c);
                s.setActive(active);
                s.setUpdatedAt(Instant.now());
                log.info("Updated severity {} active status to {}", c, active);
            }
            case "URGENCY" -> {
                UrgencyDefinitionDto u = urgenciesByCode.get(c);
                if (u == null) throw new ResourceNotFoundException("Urgency", "code", c);
                u.setActive(active);
                u.setUpdatedAt(Instant.now());
                log.info("Updated urgency {} active status to {}", c, active);
            }
            case "IMPACT" -> {
                ImpactDefinitionDto i = impactsByCode.get(c);
                if (i == null) throw new ResourceNotFoundException("Impact", "code", c);
                i.setActive(active);
                i.setUpdatedAt(Instant.now());
                log.info("Updated customer impact {} active status to {}", c, active);
            }
            default -> throw new BadRequestException("Unknown dimension: " + dimension);
        }
    }
}

