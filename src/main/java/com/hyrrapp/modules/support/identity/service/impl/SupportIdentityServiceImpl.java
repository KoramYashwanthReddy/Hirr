package com.hyrrapp.modules.support.identity.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.identity.dto.*;
import com.hyrrapp.modules.support.identity.entity.*;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAuditLogRepository;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SupportIdentityServiceImpl implements SupportIdentityService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/support-identity-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    @Autowired(required = false)
    private SupportRoleAssignmentRepository assignmentRepository;

    @Autowired(required = false)
    private SupportRoleAuditLogRepository auditLogRepository;

    private final List<SupportRoleCatalogDto> rolesCatalog = new ArrayList<>();
    private final Map<String, SupportRoleAssignmentDto> assignmentsMap = new ConcurrentHashMap<>();
    private final List<SupportRoleAuditLogDto> auditLogList = new ArrayList<>();

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Support identity catalog not found at {}, initializing built-in baseline", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                rolesCatalog.clear();
                if (root.has("rolesCatalog")) {
                    root.path("rolesCatalog").forEach(rNode -> {
                        List<String> scopes = new ArrayList<>();
                        if (rNode.has("supportedScopes")) {
                            rNode.path("supportedScopes").forEach(s -> scopes.add(s.asText()));
                        }
                        rolesCatalog.add(SupportRoleCatalogDto.builder()
                                .role(rNode.path("role").asText())
                                .title(rNode.path("title").asText())
                                .description(rNode.path("description").asText())
                                .eligibleUsers(rNode.path("eligibleUsers").asText())
                                .supportedScopes(scopes)
                                .requiresApproval(rNode.path("requiresApproval").asBoolean(false))
                                .maxConcurrentAssignments(rNode.path("maxConcurrentAssignments").asInt(10))
                                .restrictions(rNode.path("restrictions").asText())
                                .build());
                    });
                }

                assignmentsMap.clear();
                if (root.has("assignments")) {
                    root.path("assignments").forEach(aNode -> {
                        SupportRoleAssignmentDto dto = SupportRoleAssignmentDto.builder()
                                .assignmentId(aNode.path("assignmentId").asText())
                                .userId(aNode.path("userId").asLong())
                                .userEmail(aNode.path("userEmail").asText())
                                .supportRole(aNode.path("supportRole").asText())
                                .scopeType(aNode.path("scopeType").asText("GLOBAL"))
                                .scopeId(aNode.path("scopeId").isNull() ? null : aNode.path("scopeId").asText())
                                .status(aNode.path("status").asText("ACTIVE"))
                                .effectiveFrom(aNode.path("effectiveFrom").asText())
                                .expiresAt(aNode.path("expiresAt").isNull() ? null : aNode.path("expiresAt").asText())
                                .assignmentReason(aNode.path("assignmentReason").asText())
                                .assignedBy(aNode.path("assignedBy").asText("SYSTEM"))
                                .suspendedBy(aNode.path("suspendedBy").isNull() ? null : aNode.path("suspendedBy").asText())
                                .suspensionReason(aNode.path("suspensionReason").isNull() ? null : aNode.path("suspensionReason").asText())
                                .revokedBy(aNode.path("revokedBy").isNull() ? null : aNode.path("revokedBy").asText())
                                .revocationReason(aNode.path("revocationReason").isNull() ? null : aNode.path("revocationReason").asText())
                                .createdAt(aNode.path("createdAt").asText())
                                .build();
                        assignmentsMap.put(dto.getAssignmentId(), dto);
                    });
                }

                auditLogList.clear();
                if (root.has("auditRecords")) {
                    root.path("auditRecords").forEach(auNode -> {
                        auditLogList.add(SupportRoleAuditLogDto.builder()
                                .auditId(auNode.path("auditId").asText())
                                .assignmentId(auNode.path("assignmentId").asText())
                                .userId(auNode.path("userId").asLong())
                                .action(auNode.path("action").asText())
                                .previousStatus(auNode.path("previousStatus").asText())
                                .newStatus(auNode.path("newStatus").asText())
                                .actingAdmin(auNode.path("actingAdmin").asText())
                                .reason(auNode.path("reason").asText())
                                .timestamp(auNode.path("timestamp").asText())
                                .build());
                    });
                }

                log.info("Successfully loaded Support Identity catalog: {} roles, {} assignments, {} audit entries",
                        rolesCatalog.size(), assignmentsMap.size(), auditLogList.size());
            }
        } catch (Exception e) {
            log.error("Failed to load support identity catalog: {}", e.getMessage(), e);
            initFallback();
        }
    }

    private void initFallback() {
        rolesCatalog.clear();
        rolesCatalog.add(SupportRoleCatalogDto.builder()
                .role("SUPPORT_AGENT")
                .title("Tier 1 Support Agent")
                .description("Customer inquiry handling")
                .eligibleUsers("Support staff")
                .supportedScopes(List.of("GLOBAL", "COMPANY"))
                .requiresApproval(false)
                .maxConcurrentAssignments(50)
                .restrictions("No billing adjustments")
                .build());

        assignmentsMap.clear();
        SupportRoleAssignmentDto dto = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-FALLBACK-001")
                .userId(1L)
                .userEmail("admin@hyrrapp.com")
                .supportRole("SUPPORT_ADMIN")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .effectiveFrom(Instant.now().toString())
                .assignmentReason("System baseline initialization")
                .assignedBy("SYSTEM")
                .createdAt(Instant.now().toString())
                .build();
        assignmentsMap.put(dto.getAssignmentId(), dto);
    }

    @Override
    public SupportIdentitySummaryDto getSummary() {
        int total = assignmentsMap.size();
        int active = (int) assignmentsMap.values().stream().filter(a -> "ACTIVE".equalsIgnoreCase(a.getStatus())).count();
        int suspended = (int) assignmentsMap.values().stream().filter(a -> "SUSPENDED".equalsIgnoreCase(a.getStatus())).count();
        int revoked = (int) assignmentsMap.values().stream().filter(a -> "REVOKED".equalsIgnoreCase(a.getStatus())).count();
        int expired = (int) assignmentsMap.values().stream().filter(a -> "EXPIRED".equalsIgnoreCase(a.getStatus())).count();
        int global = (int) assignmentsMap.values().stream().filter(a -> "GLOBAL".equalsIgnoreCase(a.getScopeType())).count();
        int company = (int) assignmentsMap.values().stream().filter(a -> "COMPANY".equalsIgnoreCase(a.getScopeType())).count();

        return SupportIdentitySummaryDto.builder()
                .canonicalAuthority("com.hyrrapp.modules.auth (users table)")
                .passwordAuthority("HirrApp BCrypt Password Encoder")
                .totalAssignments(total)
                .activeAssignments(active)
                .suspendedAssignments(suspended)
                .revokedAssignments(revoked)
                .expiredAssignments(expired)
                .globalScopeCount(global)
                .companyScopeCount(company)
                .totalCatalogRoles(rolesCatalog.size())
                .build();
    }

    @Override
    public List<SupportRoleCatalogDto> getRolesCatalog() {
        if (rolesCatalog.isEmpty()) {
            loadCatalog();
        }
        return Collections.unmodifiableList(rolesCatalog);
    }

    @Override
    public List<SupportRoleAssignmentDto> getAssignments(String status, String role, String scopeType) {
        if (assignmentsMap.isEmpty()) {
            loadCatalog();
        }
        return assignmentsMap.values().stream()
                .filter(a -> status == null || status.isBlank() || a.getStatus().equalsIgnoreCase(status))
                .filter(a -> role == null || role.isBlank() || a.getSupportRole().equalsIgnoreCase(role))
                .filter(a -> scopeType == null || scopeType.isBlank() || a.getScopeType().equalsIgnoreCase(scopeType))
                .sorted(Comparator.comparing(SupportRoleAssignmentDto::getAssignmentId))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<SupportRoleAssignmentDto> getAssignmentById(String assignmentId) {
        if (assignmentsMap.isEmpty()) {
            loadCatalog();
        }
        return Optional.ofNullable(assignmentsMap.get(assignmentId));
    }

    @Override
    public SupportRoleAssignmentDto createAssignment(CreateSupportAssignmentRequest request, String actingAdmin) {
        if (assignmentsMap.isEmpty()) {
            loadCatalog();
        }

        // Validate role exists in approved catalog
        SupportRole approvedRole;
        try {
            approvedRole = SupportRole.valueOf(request.getSupportRole().trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("Unknown or unapproved support role: " + request.getSupportRole());
        }

        boolean roleExistsInCatalog = rolesCatalog.stream().anyMatch(r -> r.getRole().equalsIgnoreCase(approvedRole.name()));
        if (!roleExistsInCatalog) {
            throw new IllegalArgumentException("Support role not found in active catalog: " + request.getSupportRole());
        }

        SupportScopeType scopeType;
        try {
            scopeType = SupportScopeType.valueOf(request.getScopeType() != null ? request.getScopeType().trim().toUpperCase() : "GLOBAL");
        } catch (Exception e) {
            scopeType = SupportScopeType.GLOBAL;
        }

        // Guard against duplicate active assignment
        if (assignmentRepository != null && assignmentRepository.existsByUserIdAndSupportRoleAndScopeTypeAndScopeIdAndStatus(
                request.getUserId(), approvedRole, scopeType, request.getScopeId(), SupportAssignmentStatus.ACTIVE)) {
            throw new IllegalStateException("Active assignment already exists for user " + request.getUserId() + " and role " + approvedRole);
        }

        // Generate assignment ID
        String newId = "SRA-" + (1000 + assignmentsMap.size() + 1);
        String now = Instant.now().toString();

        SupportRoleAssignmentDto newAssignment = SupportRoleAssignmentDto.builder()
                .assignmentId(newId)
                .userId(request.getUserId())
                .userEmail(request.getUserEmail())
                .supportRole(approvedRole.name())
                .scopeType(scopeType.name())
                .scopeId(request.getScopeId())
                .status("ACTIVE")
                .effectiveFrom(now)
                .expiresAt(request.getExpiresAt())
                .assignmentReason(request.getAssignmentReason())
                .assignedBy(actingAdmin)
                .createdAt(now)
                .build();

        assignmentsMap.put(newId, newAssignment);

        // Record in-memory audit
        SupportRoleAuditLogDto audit = SupportRoleAuditLogDto.builder()
                .auditId("AUD-SR-" + System.currentTimeMillis())
                .assignmentId(newId)
                .userId(request.getUserId())
                .action("ASSIGNED")
                .previousStatus(null)
                .newStatus("ACTIVE")
                .actingAdmin(actingAdmin)
                .reason(request.getAssignmentReason())
                .timestamp(now)
                .build();
        auditLogList.add(audit);

        // Database persistence if repository is active
        if (assignmentRepository != null) {
            try {
                SupportRoleAssignmentEntity entity = SupportRoleAssignmentEntity.builder()
                        .assignmentId(newId)
                        .userId(request.getUserId())
                        .userEmail(request.getUserEmail())
                        .supportRole(approvedRole)
                        .scopeType(scopeType)
                        .scopeId(request.getScopeId())
                        .status(SupportAssignmentStatus.ACTIVE)
                        .assignmentReason(request.getAssignmentReason())
                        .assignedBy(actingAdmin)
                        .effectiveFrom(LocalDateTime.now())
                        .build();
                assignmentRepository.save(entity);
            } catch (Exception e) {
                log.warn("Database persistence for assignment {} deferred or unavailable: {}", newId, e.getMessage());
            }
        }

        if (auditLogRepository != null) {
            try {
                SupportRoleAuditLogEntity auditEntity = SupportRoleAuditLogEntity.builder()
                        .auditId(audit.getAuditId())
                        .assignmentId(newId)
                        .userId(request.getUserId())
                        .action("ASSIGNED")
                        .previousStatus(null)
                        .newStatus("ACTIVE")
                        .actingAdmin(actingAdmin)
                        .reason(request.getAssignmentReason())
                        .timestamp(LocalDateTime.now())
                        .build();
                auditLogRepository.save(auditEntity);
            } catch (Exception e) {
                log.warn("Database audit log persistence for assignment {} deferred: {}", newId, e.getMessage());
            }
        }

        log.info("Created support role assignment {} for user {} by {}", newId, request.getUserEmail(), actingAdmin);
        return newAssignment;
    }

    @Override
    public Optional<SupportRoleAssignmentDto> updateAssignmentStatus(String assignmentId, UpdateSupportAssignmentStatusRequest request, String actingAdmin) {
        if (assignmentsMap.isEmpty()) {
            loadCatalog();
        }

        SupportRoleAssignmentDto assignment = assignmentsMap.get(assignmentId);
        if (assignment == null) {
            return Optional.empty();
        }

        String targetStatus = request.getStatus().toUpperCase();
        String prevStatus = assignment.getStatus();
        String now = Instant.now().toString();

        if ("REVOKED".equalsIgnoreCase(prevStatus)) {
            throw new IllegalStateException("Cannot change status of a permanently REVOKED assignment");
        }

        assignment.setStatus(targetStatus);
        if ("SUSPENDED".equalsIgnoreCase(targetStatus)) {
            assignment.setSuspendedBy(actingAdmin);
            assignment.setSuspensionReason(request.getReason());
        } else if ("REVOKED".equalsIgnoreCase(targetStatus)) {
            assignment.setRevokedBy(actingAdmin);
            assignment.setRevocationReason(request.getReason());
        } else if ("ACTIVE".equalsIgnoreCase(targetStatus)) {
            assignment.setSuspendedBy(null);
            assignment.setSuspensionReason(null);
        }

        // Record audit
        SupportRoleAuditLogDto audit = SupportRoleAuditLogDto.builder()
                .auditId("AUD-SR-" + System.currentTimeMillis())
                .assignmentId(assignmentId)
                .userId(assignment.getUserId())
                .action(targetStatus)
                .previousStatus(prevStatus)
                .newStatus(targetStatus)
                .actingAdmin(actingAdmin)
                .reason(request.getReason())
                .timestamp(now)
                .build();
        auditLogList.add(audit);

        // Database sync
        if (assignmentRepository != null) {
            try {
                assignmentRepository.findByAssignmentId(assignmentId).ifPresent(entity -> {
                    entity.setStatus(SupportAssignmentStatus.valueOf(targetStatus));
                    if ("SUSPENDED".equalsIgnoreCase(targetStatus)) {
                        entity.setSuspendedBy(actingAdmin);
                        entity.setSuspensionReason(request.getReason());
                    } else if ("REVOKED".equalsIgnoreCase(targetStatus)) {
                        entity.setRevokedBy(actingAdmin);
                        entity.setRevocationReason(request.getReason());
                    } else if ("ACTIVE".equalsIgnoreCase(targetStatus)) {
                        entity.setSuspendedBy(null);
                        entity.setSuspensionReason(null);
                    }
                    assignmentRepository.save(entity);
                });
            } catch (Exception e) {
                log.warn("Database status update for assignment {} deferred: {}", assignmentId, e.getMessage());
            }
        }

        if (auditLogRepository != null) {
            try {
                SupportRoleAuditLogEntity auditEntity = SupportRoleAuditLogEntity.builder()
                        .auditId(audit.getAuditId())
                        .assignmentId(assignmentId)
                        .userId(assignment.getUserId())
                        .action(targetStatus)
                        .previousStatus(prevStatus)
                        .newStatus(targetStatus)
                        .actingAdmin(actingAdmin)
                        .reason(request.getReason())
                        .timestamp(LocalDateTime.now())
                        .build();
                auditLogRepository.save(auditEntity);
            } catch (Exception e) {
                log.warn("Database audit log persistence for update {} deferred: {}", assignmentId, e.getMessage());
            }
        }

        log.info("Updated support assignment {} status to {} by {}", assignmentId, targetStatus, actingAdmin);
        return Optional.of(assignment);
    }

    @Override
    public List<SupportRoleAuditLogDto> getAuditHistory(String assignmentId) {
        if (auditLogList.isEmpty()) {
            loadCatalog();
        }
        return auditLogList.stream()
                .filter(a -> assignmentId == null || assignmentId.isBlank() || a.getAssignmentId().equalsIgnoreCase(assignmentId))
                .sorted(Comparator.comparing(SupportRoleAuditLogDto::getTimestamp).reversed())
                .collect(Collectors.toList());
    }
}

