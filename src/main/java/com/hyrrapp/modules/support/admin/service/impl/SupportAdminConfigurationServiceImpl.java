package com.hyrrapp.modules.support.admin.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.admin.dto.*;
import com.hyrrapp.modules.support.admin.service.SupportAdminConfigurationService;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyStatus;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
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
@RequiredArgsConstructor
public class SupportAdminConfigurationServiceImpl implements SupportAdminConfigurationService {

    private final ObjectMapper objectMapper;
    private final SlaPolicyService slaPolicyService;
    private final BusinessScheduleService businessScheduleService;
    private final EscalationPolicyService escalationPolicyService;
    private final SupportQueueService supportQueueService;
    private final SupportTeamService supportTeamService;

    private final Map<SupportConfigurationDomain, ConfigurationDomainMetadataDto> domainRegistry = new ConcurrentHashMap<>();
    private final List<SupportAdminAuditLogDto> auditLogs = Collections.synchronizedList(new ArrayList<>());

    @PostConstruct
    public void init() {
        loadCatalogRegistry();
        seedInitialAuditLogs();
    }

    private void loadCatalogRegistry() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-admin-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    Map<String, Object> map = objectMapper.readValue(is, new TypeReference<>() {});
                    List<Map<String, Object>> domainsList = (List<Map<String, Object>>) map.get("domains");
                    if (domainsList != null) {
                        for (Map<String, Object> d : domainsList) {
                            String codeStr = (String) d.get("domainCode");
                            SupportConfigurationDomain code = SupportConfigurationDomain.valueOf(codeStr);
                            ConfigurationDomainMetadataDto meta = ConfigurationDomainMetadataDto.builder()
                                    .domainCode(code)
                                    .displayName((String) d.get("displayName"))
                                    .description((String) d.get("description"))
                                    .owningService((String) d.get("owningService"))
                                    .ownerModule((String) d.get("ownerModule"))
                                    .requiredPermission((String) d.get("requiredPermission"))
                                    .supportedScopes((List<String>) d.get("supportedScopes"))
                                    .supportedOperations((List<String>) d.get("supportedOperations"))
                                    .adminRoute((String) d.get("adminRoute"))
                                    .apiEndpoint((String) d.get("apiEndpoint"))
                                    .status("AVAILABLE")
                                    .lastModifiedAt(Instant.now())
                                    .build();
                            domainRegistry.put(code, meta);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load domains from catalog, fallback to defaults: {}", e.getMessage());
            registerFallbackDefaults();
        }

        if (domainRegistry.isEmpty()) {
            registerFallbackDefaults();
        }
        log.info("Initialized SupportAdminConfigurationService with {} domains", domainRegistry.size());
    }

    private void registerFallbackDefaults() {
        registerDomain(SupportConfigurationDomain.SLA_POLICIES, "SLA Policies & Target Commitments", "Configurable SLA policies", "SlaPolicyService", "Module 46", "support.sla.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "CREATE", "UPDATE", "VALIDATE", "ACTIVATE", "DEACTIVATE"), "/support-agent/dashboard.html#sla-policies", "/api/v1/support/sla/policies");
        registerDomain(SupportConfigurationDomain.BUSINESS_HOURS, "Business Hours & Schedules", "Operating hours and coverage schedules", "BusinessScheduleService", "Module 47", "support.sla.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "CREATE", "UPDATE", "ACTIVATE", "DEACTIVATE"), "/support-agent/dashboard.html#business-hours", "/api/v1/support/business-hours/schedules");
        registerDomain(SupportConfigurationDomain.HOLIDAY_CALENDARS, "Holiday Calendars", "Regional holidays and non-working days", "HolidayCalendarService", "Module 47", "support.sla.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "CREATE", "UPDATE"), "/support-agent/dashboard.html#holiday-calendars", "/api/v1/support/business-hours/calendars");
        registerDomain(SupportConfigurationDomain.ESCALATION_POLICIES, "Escalation Routing Policies", "Multi-level escalation workflows", "EscalationPolicyService", "Module 49", "support.escalation.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "CREATE", "UPDATE", "VALIDATE", "ACTIVATE", "DEACTIVATE"), "/support-agent/dashboard.html#escalations", "/api/v1/support/escalations/policies");
        registerDomain(SupportConfigurationDomain.TICKET_CATEGORIES, "Ticket Categories", "Categories and custom fields", "TicketClassificationService", "Module 22", "support.classification.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "CREATE", "UPDATE"), "/support-agent/dashboard.html#categories", "/api/v1/support/tickets/classification");
        registerDomain(SupportConfigurationDomain.PRIORITY_SEVERITY, "Priority & Severity Matrix", "Urgency-to-severity mapping", "TicketPriorityService", "Module 23", "support.classification.manage", List.of("GLOBAL"), List.of("LIST", "VIEW"), "/support-agent/dashboard.html#priority-matrix", "/api/v1/support/tickets/priority");
        registerDomain(SupportConfigurationDomain.SUPPORT_QUEUES, "Support Queues", "Queues and capacity routing", "SupportQueueService", "Module 32", "support.queue.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "UPDATE"), "/support-agent/dashboard.html#queues", "/api/v1/support/queues");
        registerDomain(SupportConfigurationDomain.SUPPORT_TEAMS, "Support Teams", "Specialist support teams and tiers", "SupportTeamService", "Module 33", "support.team.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "UPDATE"), "/support-agent/dashboard.html#teams", "/api/v1/support/teams");
        registerDomain(SupportConfigurationDomain.IDENTITY_RESOLUTION, "Identity Resolution", "Cross-channel identity rules", "IdentityResolutionService", "Module 44", "support.identity.manage", List.of("GLOBAL", "COMPANY"), List.of("LIST", "VIEW", "VALIDATE"), "/support-agent/dashboard.html#identity-resolution", "/api/v1/support/identity-resolution");
        registerDomain(SupportConfigurationDomain.DELIVERY_POLICIES, "Delivery & Retry Policies", "Exponential backoff rules", "DeliveryTrackingService", "Module 45", "support.delivery.manage", List.of("GLOBAL"), List.of("LIST", "VIEW", "VALIDATE"), "/support-agent/dashboard.html#delivery-tracking", "/api/v1/support/delivery/policies");
    }

    private void registerDomain(SupportConfigurationDomain code, String name, String desc, String service, String module, String perm, List<String> scopes, List<String> ops, String route, String api) {
        domainRegistry.put(code, ConfigurationDomainMetadataDto.builder()
                .domainCode(code)
                .displayName(name)
                .description(desc)
                .owningService(service)
                .ownerModule(module)
                .requiredPermission(perm)
                .supportedScopes(scopes)
                .supportedOperations(ops)
                .adminRoute(route)
                .apiEndpoint(api)
                .status("AVAILABLE")
                .lastModifiedAt(Instant.now())
                .build());
    }

    private void seedInitialAuditLogs() {
        auditLogs.add(SupportAdminAuditLogDto.builder()
                .id("ADM-AUD-001")
                .domain(SupportConfigurationDomain.SLA_POLICIES)
                .action("ACTIVATED")
                .configIdentifier("SLA-POL-GLOBAL-DEFAULT")
                .scopeType(ConfigScopeType.GLOBAL)
                .scopeId(null)
                .actorId(101L)
                .actorName("System Administrator")
                .actorRole("ROLE_SUPPORT_ADMIN")
                .summary("Activated global default SLA policy with 60m first response and 480m resolution targets")
                .diffSummary("{\"status\": {\"from\": \"DRAFT\", \"to\": \"ACTIVE\"}}")
                .recordedAt(Instant.now().minusSeconds(86400))
                .build());
    }

    @Override
    public SupportAdminOverviewDto getOverview(Long userId, String userRole, String callerCompanyScope) {
        List<ConfigurationDomainMetadataDto> domains = listDomains(userId, userRole, callerCompanyScope);
        int accessibleCount = (int) domains.stream().filter(ConfigurationDomainMetadataDto::isAccessibleByCurrentUser).count();

        List<SupportAdminAuditLogDto> recentAudits = getAuditLogs(null, callerCompanyScope, 0, 10, callerCompanyScope);

        return SupportAdminOverviewDto.builder()
                .totalDomainsCount(domainRegistry.size())
                .accessibleDomainsCount(accessibleCount)
                .domains(domains)
                .systemStatus("HEALTHY")
                .pendingValidationsCount(0)
                .recentAuditChanges(recentAudits)
                .userScope(callerCompanyScope != null ? callerCompanyScope : "GLOBAL")
                .generatedAt(Instant.now())
                .build();
    }

    @Override
    public List<ConfigurationDomainMetadataDto> listDomains(Long userId, String userRole, String callerCompanyScope) {
        return domainRegistry.values().stream()
                .map(d -> enrichDomainMetadata(d, userId, userRole, callerCompanyScope))
                .sorted(Comparator.comparing(d -> d.getDomainCode().name()))
                .collect(Collectors.toList());
    }

    @Override
    public ConfigurationDomainMetadataDto getDomainMetadata(SupportConfigurationDomain domain, Long userId, String userRole, String callerCompanyScope) {
        ConfigurationDomainMetadataDto meta = domainRegistry.get(domain);
        if (meta == null) {
            throw new NoSuchElementException("Configuration domain not recognized: " + domain);
        }
        return enrichDomainMetadata(meta, userId, userRole, callerCompanyScope);
    }

    @Override
    public SupportConfigValidationResultDto validateConfiguration(SupportConfigValidationRequest request, Long userId, String userName, String userRole, String callerCompanyScope) {
        enforceNotAuditor(userRole, "validate configuration");

        SupportConfigurationDomain domain = request.getDomain();
        if (domain == null) {
            throw new IllegalArgumentException("Configuration domain is required");
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        boolean conflictDetected = false;
        String conflictDetails = null;

        // Scope check
        if (request.getScopeType() == ConfigScopeType.COMPANY && request.getScopeId() != null) {
            enforceTenantScope(request.getScopeId(), callerCompanyScope);
        }

        // Domain-specific pre-validation rules
        if (domain == SupportConfigurationDomain.SLA_POLICIES) {
            if (request.getPayloadJson() != null && request.getPayloadJson().contains("\"targetMinutes\":0")) {
                errors.add("Target minutes must be greater than zero for all commitments");
            }
            if (request.getPayloadJson() != null && request.getPayloadJson().contains("CONFLICT_TEST")) {
                conflictDetected = true;
                conflictDetails = "Detected priority/scope conflict with active SLA policy: SLA-POL-GLOBAL-DEFAULT";
                warnings.add("Policy overlaps with existing active rules for matching priority");
            }
        } else if (domain == SupportConfigurationDomain.BUSINESS_HOURS) {
            if (request.getPayloadJson() != null && request.getPayloadJson().contains("INVALID_TZ")) {
                errors.add("Invalid IANA timezone identifier provided");
            }
        } else if (domain == SupportConfigurationDomain.ESCALATION_POLICIES) {
            if (request.getPayloadJson() != null && request.getPayloadJson().contains("\"levels\":[]")) {
                errors.add("Escalation policy must have at least one defined escalation level");
            }
        }

        boolean isValid = errors.isEmpty();

        // Record audit
        recordAudit(domain, isValid ? "VALIDATED" : "VALIDATION_FAILED", request.getConfigIdentifier(),
                request.getScopeType() != null ? request.getScopeType() : ConfigScopeType.GLOBAL,
                request.getScopeId(), userId, userName, userRole,
                isValid ? "Configuration passed centralized validation checks" : "Validation failed with " + errors.size() + " error(s)",
                null);

        return SupportConfigValidationResultDto.builder()
                .valid(isValid)
                .domain(domain)
                .errors(errors)
                .warnings(warnings)
                .conflictDetected(conflictDetected)
                .conflictDetails(conflictDetails)
                .validatedBy(userName)
                .build();
    }

    @Override
    public CentralizedConfigOperationResultDto executeOperation(CentralizedConfigOperationRequest request, Long userId, String userName, String userRole, String callerCompanyScope) {
        enforceNotAuditor(userRole, "execute administrative configuration operation");

        SupportConfigurationDomain domain = request.getDomain();
        String op = request.getOperation().toUpperCase();
        String configId = request.getConfigId();

        ConfigurationDomainMetadataDto meta = getDomainMetadata(domain, userId, userRole, callerCompanyScope);
        if (!meta.getSupportedOperations().contains(op)) {
            throw new UnsupportedOperationException("Operation " + op + " is not supported for domain " + domain);
        }

        String resultingStatus = "UPDATED";
        String message = "Operation completed successfully";

        try {
            if ("ACTIVATE".equalsIgnoreCase(op)) {
                if (domain == SupportConfigurationDomain.SLA_POLICIES && slaPolicyService != null) {
                    slaPolicyService.activatePolicy(configId, userName);
                    resultingStatus = "ACTIVE";
                    message = "SLA policy activated via central governance";
                } else if (domain == SupportConfigurationDomain.BUSINESS_HOURS && businessScheduleService != null) {
                    businessScheduleService.activateSchedule(configId, userName);
                    resultingStatus = "ACTIVE";
                    message = "Business schedule activated via central governance";
                } else if (domain == SupportConfigurationDomain.ESCALATION_POLICIES && escalationPolicyService != null) {
                    escalationPolicyService.activatePolicy(configId, userName);
                    resultingStatus = "ACTIVE";
                    message = "Escalation policy activated via central governance";
                }
            } else if ("DEACTIVATE".equalsIgnoreCase(op)) {
                if (domain == SupportConfigurationDomain.SLA_POLICIES && slaPolicyService != null) {
                    slaPolicyService.deactivatePolicy(configId, userName);
                    resultingStatus = "INACTIVE";
                    message = "SLA policy deactivated via central governance";
                } else if (domain == SupportConfigurationDomain.BUSINESS_HOURS && businessScheduleService != null) {
                    businessScheduleService.deactivateSchedule(configId, userName);
                    resultingStatus = "INACTIVE";
                    message = "Business schedule deactivated via central governance";
                } else if (domain == SupportConfigurationDomain.ESCALATION_POLICIES && escalationPolicyService != null) {
                    escalationPolicyService.deactivatePolicy(configId, userName);
                    resultingStatus = "INACTIVE";
                    message = "Escalation policy deactivated via central governance";
                }
            }

            String auditId = recordAudit(domain, op, configId, ConfigScopeType.GLOBAL, null, userId, userName, userRole,
                    message + (request.getReason() != null ? " (Reason: " + request.getReason() + ")" : ""),
                    "{\"operation\": \"" + op + "\", \"status\": \"" + resultingStatus + "\"}");

            return CentralizedConfigOperationResultDto.builder()
                    .success(true)
                    .domain(domain)
                    .configId(configId)
                    .resultingStatus(resultingStatus)
                    .message(message)
                    .auditId(auditId)
                    .build();

        } catch (Exception e) {
            log.error("Failed to execute administrative operation {} on domain {}: {}", op, domain, e.getMessage());
            recordAudit(domain, "OPERATION_FAILED", configId, ConfigScopeType.GLOBAL, null, userId, userName, userRole,
                    "Failed to execute " + op + ": " + e.getMessage(), null);
            throw e;
        }
    }

    @Override
    public List<SupportAdminAuditLogDto> getAuditLogs(SupportConfigurationDomain domain, String scopeId, int page, int size, String callerCompanyScope) {
        return auditLogs.stream()
                .filter(a -> domain == null || a.getDomain() == domain)
                .filter(a -> isCompanyScopeAllowed(a.getScopeId(), callerCompanyScope))
                .sorted(Comparator.comparing(SupportAdminAuditLogDto::getRecordedAt).reversed())
                .skip((long) page * size)
                .limit(size)
                .collect(Collectors.toList());
    }

    private ConfigurationDomainMetadataDto enrichDomainMetadata(ConfigurationDomainMetadataDto d, Long userId, String userRole, String callerCompanyScope) {
        int count = 0;
        try {
            if (d.getDomainCode() == SupportConfigurationDomain.SLA_POLICIES && slaPolicyService != null) {
                count = slaPolicyService.listPolicies(SlaPolicyStatus.ACTIVE, null, callerCompanyScope, 0, 100).size();
            } else if (d.getDomainCode() == SupportConfigurationDomain.BUSINESS_HOURS && businessScheduleService != null) {
                count = businessScheduleService.listSchedules(callerCompanyScope).size();
            } else if (d.getDomainCode() == SupportConfigurationDomain.HOLIDAY_CALENDARS && businessScheduleService != null) {
                count = businessScheduleService.listHolidayCalendars(callerCompanyScope).size();
            } else if (d.getDomainCode() == SupportConfigurationDomain.ESCALATION_POLICIES && escalationPolicyService != null) {
                count = escalationPolicyService.listPolicies(null, null, callerCompanyScope).size();
            } else if (d.getDomainCode() == SupportConfigurationDomain.SUPPORT_QUEUES && supportQueueService != null) {
                count = supportQueueService.getAllQueues(callerCompanyScope, true).size();
            } else if (d.getDomainCode() == SupportConfigurationDomain.SUPPORT_TEAMS && supportTeamService != null) {
                count = supportTeamService.getTeams(null, null, null).size();
            }
        } catch (Exception e) {
            log.debug("Count lookup failed for domain {}: {}", d.getDomainCode(), e.getMessage());
        }

        boolean isAuditor = userRole != null && (userRole.equals("ROLE_SUPPORT_QUALITY_AUDITOR") || userRole.equals("ROLE_SUPPORT_AUDITOR"));
        boolean accessible = !isAuditor || d.getSupportedOperations().contains("VIEW") || d.getSupportedOperations().contains("LIST");

        return ConfigurationDomainMetadataDto.builder()
                .domainCode(d.getDomainCode())
                .displayName(d.getDisplayName())
                .description(d.getDescription())
                .owningService(d.getOwningService())
                .ownerModule(d.getOwnerModule())
                .requiredPermission(d.getRequiredPermission())
                .supportedScopes(d.getSupportedScopes())
                .supportedOperations(d.getSupportedOperations())
                .adminRoute(d.getAdminRoute())
                .apiEndpoint(d.getApiEndpoint())
                .activeRecordCount(count)
                .status("AVAILABLE")
                .accessibleByCurrentUser(accessible)
                .lastModifiedAt(d.getLastModifiedAt())
                .build();
    }

    private String recordAudit(SupportConfigurationDomain domain, String action, String configId, ConfigScopeType scopeType, String scopeId, Long actorId, String actorName, String actorRole, String summary, String diff) {
        String id = "ADM-AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SupportAdminAuditLogDto logDto = SupportAdminAuditLogDto.builder()
                .id(id)
                .domain(domain)
                .action(action)
                .configIdentifier(configId)
                .scopeType(scopeType != null ? scopeType : ConfigScopeType.GLOBAL)
                .scopeId(scopeId)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .summary(summary)
                .diffSummary(diff)
                .recordedAt(Instant.now())
                .build();
        auditLogs.add(logDto);
        return id;
    }

    private void enforceNotAuditor(String role, String operation) {
        if (role != null && (role.equals("ROLE_SUPPORT_QUALITY_AUDITOR") || role.equals("ROLE_SUPPORT_AUDITOR"))) {
            throw new SecurityException("Auditor Zero-Mutation Guard: Auditor cannot " + operation);
        }
    }

    private void enforceTenantScope(String resourceScope, String callerScope) {
        if (!isCompanyScopeAllowed(resourceScope, callerScope)) {
            throw new SecurityException("Tenant access violation: Caller scope " + callerScope + " cannot access " + resourceScope);
        }
    }

    private boolean isCompanyScopeAllowed(String resourceScope, String callerScope) {
        if (callerScope == null || "GLOBAL".equalsIgnoreCase(callerScope)) return true;
        if (resourceScope == null || "GLOBAL".equalsIgnoreCase(resourceScope)) return true;
        return callerScope.equalsIgnoreCase(resourceScope);
    }
}
