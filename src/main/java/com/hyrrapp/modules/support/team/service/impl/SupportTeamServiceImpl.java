package com.hyrrapp.modules.support.team.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.team.dto.*;
import com.hyrrapp.modules.support.team.entity.SupportTeamAuditLogEntity;
import com.hyrrapp.modules.support.team.entity.SupportTeamEntity;
import com.hyrrapp.modules.support.team.entity.SupportTeamMembershipEntity;
import com.hyrrapp.modules.support.team.repository.SupportTeamAuditLogRepository;
import com.hyrrapp.modules.support.team.repository.SupportTeamMembershipRepository;
import com.hyrrapp.modules.support.team.repository.SupportTeamRepository;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SupportTeamServiceImpl implements SupportTeamService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/support-team-catalog.json";

    private final SupportIdentityService supportIdentityService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    @Autowired(required = false)
    private SupportTeamRepository teamRepository;

    @Autowired(required = false)
    private SupportTeamMembershipRepository membershipRepository;

    @Autowired(required = false)
    private SupportTeamAuditLogRepository teamAuditLogRepository;

    private final Map<String, SupportTeamDto> teamsMap = new ConcurrentHashMap<>();
    private final Map<String, SupportTeamMembershipDto> membershipsMap = new ConcurrentHashMap<>();
    private final List<SupportTeamAuditLogDto> auditLogList = Collections.synchronizedList(new ArrayList<>());
    private final List<String> availableDepartments = new ArrayList<>(List.of(
            "CUSTOMER_SUPPORT", "TECHNICAL_OPERATIONS", "BILLING_OPERATIONS", "ENTERPRISE_ACCOUNTS", "COMPLIANCE"
    ));

    public SupportTeamServiceImpl(SupportIdentityService supportIdentityService) {
        this.supportIdentityService = supportIdentityService;
        this.teamRepository = null;
        this.membershipRepository = null;
        this.teamAuditLogRepository = null;
    }

    @Autowired
    public SupportTeamServiceImpl(
            SupportIdentityService supportIdentityService,
            @Autowired(required = false) SupportTeamRepository teamRepository,
            @Autowired(required = false) SupportTeamMembershipRepository membershipRepository,
            @Autowired(required = false) SupportTeamAuditLogRepository teamAuditLogRepository) {
        this.supportIdentityService = supportIdentityService;
        this.teamRepository = teamRepository;
        this.membershipRepository = membershipRepository;
        this.teamAuditLogRepository = teamAuditLogRepository;
    }

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Support team catalog not found at {}, initializing built-in baseline", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                teamsMap.clear();
                if (root.has("teams")) {
                    root.path("teams").forEach(tNode -> {
                        String dept = tNode.path("department").asText("CUSTOMER_SUPPORT");
                        String dId = tNode.has("departmentId") ? tNode.path("departmentId").asText() : "DEPT-" + dept.replace('_', '-');
                        SupportTeamDto team = SupportTeamDto.builder()
                                .teamId(tNode.path("teamId").asText())
                                .name(tNode.path("name").asText())
                                .description(tNode.path("description").asText())
                                .department(dept)
                                .departmentId(dId)
                                .scopeType(tNode.path("scopeType").asText("GLOBAL"))
                                .scopeId(tNode.path("scopeId").isNull() ? null : tNode.path("scopeId").asText())
                                .managerUserId(tNode.path("managerUserId").isNull() ? null : tNode.path("managerUserId").asLong())
                                .managerEmail(tNode.path("managerEmail").isNull() ? null : tNode.path("managerEmail").asText())
                                .status(tNode.path("status").asText("ACTIVE"))
                                .activeMemberCount(tNode.path("activeMemberCount").asInt(0))
                                .createdAt(tNode.path("createdAt").asText())
                                .updatedAt(tNode.path("updatedAt").asText())
                                .createdBy(tNode.path("createdBy").asText("SYSTEM_BOOTSTRAP"))
                                .build();
                        teamsMap.put(team.getTeamId(), team);
                    });
                }

                membershipsMap.clear();
                if (root.has("memberships")) {
                    root.path("memberships").forEach(mNode -> {
                        SupportTeamMembershipDto mem = SupportTeamMembershipDto.builder()
                                .membershipId(mNode.path("membershipId").asText())
                                .teamId(mNode.path("teamId").asText())
                                .teamName(mNode.path("teamName").asText())
                                .userId(mNode.path("userId").asLong())
                                .userEmail(mNode.path("userEmail").asText())
                                .teamRole(mNode.path("teamRole").asText("MEMBER"))
                                .status(mNode.path("status").asText("ACTIVE"))
                                .effectiveFrom(mNode.path("effectiveFrom").asText())
                                .expiresAt(mNode.path("expiresAt").isNull() ? null : mNode.path("expiresAt").asText())
                                .addedBy(mNode.path("addedBy").asText("SYSTEM_BOOTSTRAP"))
                                .reason(mNode.path("reason").asText())
                                .createdAt(mNode.path("createdAt").asText())
                                .build();
                        membershipsMap.put(mem.getMembershipId(), mem);
                    });
                }

                auditLogList.clear();
                if (root.has("auditRecords")) {
                    root.path("auditRecords").forEach(aNode -> {
                        auditLogList.add(SupportTeamAuditLogDto.builder()
                                .auditId(aNode.path("auditId").asText())
                                .entityType(aNode.path("entityType").asText())
                                .entityId(aNode.path("entityId").asText())
                                .teamId(aNode.path("teamId").asText())
                                .userId(aNode.path("userId").isNull() ? null : aNode.path("userId").asLong())
                                .action(aNode.path("action").asText())
                                .previousState(aNode.path("previousState").asText())
                                .newState(aNode.path("newState").asText())
                                .actingAdmin(aNode.path("actingAdmin").asText())
                                .reason(aNode.path("reason").asText())
                                .timestamp(aNode.path("timestamp").asText())
                                .build());
                    });
                }
                recalculateActiveMemberCounts();
                syncToRepositories();
                log.info("Loaded {} support teams, {} memberships, and {} audit records",
                        teamsMap.size(), membershipsMap.size(), auditLogList.size());
            }
        } catch (Exception e) {
            log.error("Failed to load support team catalog JSON, using fallback baseline", e);
            initFallback();
        }
    }

    private void syncToRepositories() {
        if (teamRepository != null) {
            for (SupportTeamDto t : teamsMap.values()) {
                if (!teamRepository.existsByTeamId(t.getTeamId())) {
                    SupportScopeType scopeType = "COMPANY".equalsIgnoreCase(t.getScopeType())
                            ? SupportScopeType.COMPANY : SupportScopeType.GLOBAL;
                    SupportTeamEntity entity = SupportTeamEntity.builder()
                            .teamId(t.getTeamId())
                            .name(t.getName())
                            .description(t.getDescription())
                            .department(t.getDepartment())
                            .departmentId(t.getDepartmentId() != null ? t.getDepartmentId() : "DEPT-" + t.getDepartment().replace('_', '-'))
                            .scopeType(scopeType)
                            .scopeId(t.getScopeId())
                            .managerUserId(t.getManagerUserId())
                            .managerEmail(t.getManagerEmail())
                            .status(t.getStatus())
                            .createdBy(t.getCreatedBy() != null ? t.getCreatedBy() : "SYSTEM_BOOTSTRAP")
                            .build();
                    try {
                        teamRepository.save(entity);
                    } catch (DataIntegrityViolationException ex) {
                        log.warn("Skipping seed team persistence for {} (referenced user not yet present): {}", t.getTeamId(), ex.getMostSpecificCause().getMessage());
                    }
                }
            }
        }

        if (membershipRepository != null) {
            for (SupportTeamMembershipDto m : membershipsMap.values()) {
                if (membershipRepository.findByMembershipId(m.getMembershipId()).isEmpty()) {
                    LocalDateTime exp = null;
                    if (m.getExpiresAt() != null) {
                        try {
                            exp = LocalDateTime.ofInstant(Instant.parse(m.getExpiresAt()), ZoneOffset.UTC);
                        } catch (Exception ignored) {}
                    }
                    SupportTeamMembershipEntity entity = SupportTeamMembershipEntity.builder()
                            .membershipId(m.getMembershipId())
                            .teamId(m.getTeamId())
                            .userId(m.getUserId())
                            .userEmail(m.getUserEmail())
                            .teamRole(m.getTeamRole() != null ? m.getTeamRole() : "MEMBER")
                            .status(m.getStatus())
                            .effectiveFrom(LocalDateTime.now())
                            .expiresAt(exp)
                            .addedBy(m.getAddedBy() != null ? m.getAddedBy() : "SYSTEM_BOOTSTRAP")
                            .reason(m.getReason() != null ? m.getReason() : "Bootstrap membership")
                            .build();
                    try {
                        membershipRepository.save(entity);
                    } catch (DataIntegrityViolationException ex) {
                        log.warn("Skipping seed membership persistence for {} (referenced user/team not yet present): {}", m.getMembershipId(), ex.getMostSpecificCause().getMessage());
                    }
                }
            }
        }
    }

    private void initFallback() {
        teamsMap.clear();
        membershipsMap.clear();
        auditLogList.clear();

        SupportTeamDto t1 = SupportTeamDto.builder()
                .teamId("STM-GLOBAL-TIER1")
                .name("Tier 1 Global Intake & Triage")
                .description("Primary intake team for general candidate and user inquiries")
                .department("CUSTOMER_SUPPORT")
                .scopeType("GLOBAL")
                .managerUserId(2L)
                .managerEmail("lead.support@hyrrapp.com")
                .status("ACTIVE")
                .activeMemberCount(1)
                .createdAt(Instant.now().toString())
                .updatedAt(Instant.now().toString())
                .createdBy("SYSTEM_BOOTSTRAP")
                .build();
        teamsMap.put(t1.getTeamId(), t1);

        SupportTeamMembershipDto m1 = SupportTeamMembershipDto.builder()
                .membershipId("MEM-1001")
                .teamId(t1.getTeamId())
                .teamName(t1.getName())
                .userId(2L)
                .userEmail("lead.support@hyrrapp.com")
                .teamRole("LEAD")
                .status("ACTIVE")
                .effectiveFrom(Instant.now().toString())
                .addedBy("SYSTEM_BOOTSTRAP")
                .reason("Designated Lead")
                .createdAt(Instant.now().toString())
                .build();
        membershipsMap.put(m1.getMembershipId(), m1);
        syncToRepositories();
    }

    private void recalculateActiveMemberCounts() {
        Map<String, Long> counts = membershipsMap.values().stream()
                .filter(m -> "ACTIVE".equalsIgnoreCase(m.getStatus()) && !isExpired(m.getExpiresAt()))
                .collect(Collectors.groupingBy(SupportTeamMembershipDto::getTeamId, Collectors.counting()));

        teamsMap.values().forEach(t -> {
            t.setActiveMemberCount(counts.getOrDefault(t.getTeamId(), 0L).intValue());
        });
    }

    private boolean isExpired(String expiresAt) {
        if (expiresAt == null) return false;
        try {
            return Instant.parse(expiresAt).isBefore(Instant.now());
        } catch (Exception ignored) {
            return false;
        }
    }

    @Override
    public SupportTeamSummaryDto getSummary() {
        recalculateActiveMemberCounts();
        int activeTeams = (int) teamsMap.values().stream().filter(t -> "ACTIVE".equalsIgnoreCase(t.getStatus())).count();
        int inactiveTeams = (int) teamsMap.values().stream().filter(t -> "INACTIVE".equalsIgnoreCase(t.getStatus())).count();
        int archivedTeams = (int) teamsMap.values().stream().filter(t -> "ARCHIVED".equalsIgnoreCase(t.getStatus())).count();

        int activeMembers = (int) membershipsMap.values().stream()
                .filter(m -> "ACTIVE".equalsIgnoreCase(m.getStatus()) && !isExpired(m.getExpiresAt()))
                .count();
        int suspendedMembers = (int) membershipsMap.values().stream()
                .filter(m -> "SUSPENDED".equalsIgnoreCase(m.getStatus()))
                .count();

        int globalTeams = (int) teamsMap.values().stream().filter(t -> "GLOBAL".equalsIgnoreCase(t.getScopeType())).count();
        int companyTeams = (int) teamsMap.values().stream().filter(t -> "COMPANY".equalsIgnoreCase(t.getScopeType())).count();

        return SupportTeamSummaryDto.builder()
                .totalTeams(teamsMap.size())
                .activeTeams(activeTeams)
                .inactiveTeams(inactiveTeams)
                .archivedTeams(archivedTeams)
                .totalMemberships(membershipsMap.size())
                .activeMemberships(activeMembers)
                .suspendedMemberships(suspendedMembers)
                .globalTeamsCount(globalTeams)
                .companyTeamsCount(companyTeams)
                .availableDepartments(new ArrayList<>(availableDepartments))
                .build();
    }

    @Override
    public List<SupportTeamDto> getTeams(String status, String scopeType, String department) {
        recalculateActiveMemberCounts();
        return teamsMap.values().stream()
                .filter(t -> status == null || status.isBlank() || t.getStatus().equalsIgnoreCase(status))
                .filter(t -> scopeType == null || scopeType.isBlank() || t.getScopeType().equalsIgnoreCase(scopeType))
                .filter(t -> department == null || department.isBlank() || t.getDepartment().equalsIgnoreCase(department))
                .sorted(Comparator.comparing(SupportTeamDto::getName))
                .toList();
    }

    @Override
    public Optional<SupportTeamDto> getTeamById(String teamId) {
        recalculateActiveMemberCounts();
        return Optional.ofNullable(teamsMap.get(teamId));
    }

    @Override
    public SupportTeamDto createTeam(CreateSupportTeamRequest request, String actingAdmin) {
        // Validate name uniqueness within scope
        boolean exists = teamsMap.values().stream().anyMatch(t ->
                t.getName().equalsIgnoreCase(request.getName()) &&
                t.getScopeType().equalsIgnoreCase(request.getScopeType()) &&
                Objects.equals(t.getScopeId(), request.getScopeId())
        );
        if (exists) {
            throw new IllegalArgumentException("A support team with name '" + request.getName() + "' already exists in scope " + request.getScopeType());
        }

        if ("COMPANY".equalsIgnoreCase(request.getScopeType()) && (request.getScopeId() == null || request.getScopeId().isBlank())) {
            throw new IllegalArgumentException("Company-scoped team requires a non-blank scopeId (company identifier): scopeId is required for COMPANY scoped teams");
        }
        if ("GLOBAL".equalsIgnoreCase(request.getScopeType()) && request.getScopeId() != null && !request.getScopeId().isBlank()) {
            throw new IllegalArgumentException("scopeId must be null or blank for GLOBAL teams");
        }

        String teamId = "STM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String now = Instant.now().toString();

        String deptId = request.getDepartmentId();
        if (deptId == null || deptId.isBlank()) {
            deptId = "DEPT-" + request.getDepartment().trim().toUpperCase().replace('_', '-');
        }

        SupportTeamDto team = SupportTeamDto.builder()
                .teamId(teamId)
                .name(request.getName().trim())
                .description(request.getDescription().trim())
                .department(request.getDepartment().trim().toUpperCase())
                .departmentId(deptId)
                .scopeType(request.getScopeType().trim().toUpperCase())
                .scopeId(request.getScopeId() != null ? request.getScopeId().trim() : null)
                .managerUserId(request.getManagerUserId())
                .managerEmail(request.getManagerEmail())
                .status("ACTIVE")
                .activeMemberCount(0)
                .createdAt(now)
                .updatedAt(now)
                .createdBy(actingAdmin != null ? actingAdmin : "SYSTEM")
                .build();

        teamsMap.put(teamId, team);

        if (teamRepository != null) {
            SupportScopeType st = "COMPANY".equalsIgnoreCase(team.getScopeType())
                    ? SupportScopeType.COMPANY : SupportScopeType.GLOBAL;
            SupportTeamEntity entity = SupportTeamEntity.builder()
                    .teamId(teamId)
                    .name(team.getName())
                    .description(team.getDescription())
                    .department(team.getDepartment())
                    .departmentId(team.getDepartmentId())
                    .scopeType(st)
                    .scopeId(team.getScopeId())
                    .managerUserId(team.getManagerUserId())
                    .managerEmail(team.getManagerEmail())
                    .status(team.getStatus())
                    .createdBy(team.getCreatedBy())
                    .build();
            teamRepository.save(entity);
        }

        logAudit("TEAM", teamId, teamId, request.getManagerUserId(), "TEAM_CREATED", "NONE", "ACTIVE", actingAdmin, request.getReason());
        log.info("Created support team {} ({}) by {}", teamId, team.getName(), actingAdmin);
        return team;
    }

    @Override
    public Optional<SupportTeamDto> updateTeam(String teamId, UpdateSupportTeamRequest request, String actingAdmin) {
        SupportTeamDto team = teamsMap.get(teamId);
        if (team == null) {
            return Optional.empty();
        }
        if ("ARCHIVED".equalsIgnoreCase(team.getStatus())) {
            throw new IllegalStateException("Archived support team cannot be modified");
        }

        String prevState = "name=" + team.getName() + ",dept=" + team.getDepartment() + ",mgr=" + team.getManagerUserId();

        team.setName(request.getName().trim());
        team.setDescription(request.getDescription().trim());
        team.setDepartment(request.getDepartment().trim().toUpperCase());
        if (request.getDepartmentId() != null && !request.getDepartmentId().isBlank()) {
            team.setDepartmentId(request.getDepartmentId().trim());
        } else {
            team.setDepartmentId("DEPT-" + request.getDepartment().trim().toUpperCase().replace('_', '-'));
        }
        team.setManagerUserId(request.getManagerUserId());
        team.setManagerEmail(request.getManagerEmail());
        team.setUpdatedAt(Instant.now().toString());

        if (teamRepository != null) {
            teamRepository.findByTeamId(teamId).ifPresent(entity -> {
                entity.setName(team.getName());
                entity.setDescription(team.getDescription());
                entity.setDepartment(team.getDepartment());
                entity.setDepartmentId(team.getDepartmentId());
                entity.setManagerUserId(team.getManagerUserId());
                entity.setManagerEmail(team.getManagerEmail());
                teamRepository.save(entity);
            });
        }

        String newState = "name=" + team.getName() + ",dept=" + team.getDepartment() + ",mgr=" + team.getManagerUserId();

        logAudit("TEAM", teamId, teamId, request.getManagerUserId(), "TEAM_UPDATED", prevState, newState, actingAdmin, request.getReason());
        return Optional.of(team);
    }

    @Override
    public Optional<SupportTeamDto> updateTeamStatus(String teamId, UpdateSupportTeamStatusRequest request, String actingAdmin) {
        SupportTeamDto team = teamsMap.get(teamId);
        if (team == null) {
            return Optional.empty();
        }

        String currentStatus = team.getStatus();
        String newStatus = request.getNewStatus().trim().toUpperCase();

        if ("ARCHIVED".equalsIgnoreCase(currentStatus)) {
            throw new IllegalStateException("Cannot change status of an ARCHIVED team (terminal state)");
        }

        if (!List.of("ACTIVE", "INACTIVE", "ARCHIVED").contains(newStatus)) {
            throw new IllegalArgumentException("Invalid team status: " + newStatus);
        }

        team.setStatus(newStatus);
        team.setUpdatedAt(Instant.now().toString());

        if (teamRepository != null) {
            teamRepository.findByTeamId(teamId).ifPresent(entity -> {
                entity.setStatus(newStatus);
                teamRepository.save(entity);
            });
        }

        logAudit("TEAM", teamId, teamId, team.getManagerUserId(), "TEAM_STATUS_CHANGED", currentStatus, newStatus, actingAdmin, request.getReason());
        return Optional.of(team);
    }

    @Override
    public List<SupportTeamMembershipDto> getTeamMembers(String teamId, String status) {
        return membershipsMap.values().stream()
                .filter(m -> m.getTeamId().equals(teamId))
                .filter(m -> status == null || status.isBlank() || m.getStatus().equalsIgnoreCase(status))
                .sorted(Comparator.comparing(SupportTeamMembershipDto::getCreatedAt).reversed())
                .toList();
    }

    @Override
    public SupportTeamMembershipDto addTeamMember(String teamId, AddTeamMemberRequest request, String actingAdmin) {
        SupportTeamDto team = teamsMap.get(teamId);
        if (team == null) {
            throw new IllegalArgumentException("Team " + teamId + " does not exist");
        }
        if ("ARCHIVED".equalsIgnoreCase(team.getStatus())) {
            throw new IllegalStateException("Cannot add members to an ARCHIVED team");
        }

        // Prevent duplicate active membership
        boolean duplicate = membershipsMap.values().stream().anyMatch(m ->
                m.getTeamId().equals(teamId) &&
                m.getUserId().equals(request.getUserId()) &&
                "ACTIVE".equalsIgnoreCase(m.getStatus())
        );
        if (duplicate) {
            throw new IllegalArgumentException("User #" + request.getUserId() + " is already an active member of team " + teamId);
        }

        // Verify user has an active support role (Module 16 integration)
        List<SupportRoleAssignmentDto> assignments = supportIdentityService.getAssignments("ACTIVE", null, null);
        boolean hasSupportRole = assignments.stream().anyMatch(a -> a.getUserId().equals(request.getUserId()));
        if (!hasSupportRole) {
            log.warn("User {} added to team {} without prior active support role assignment", request.getUserId(), teamId);
        }

        String memId = "MEM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String now = Instant.now().toString();

        SupportTeamMembershipDto membership = SupportTeamMembershipDto.builder()
                .membershipId(memId)
                .teamId(teamId)
                .teamName(team.getName())
                .userId(request.getUserId())
                .userEmail(request.getUserEmail().trim())
                .teamRole(request.getTeamRole() != null ? request.getTeamRole().trim().toUpperCase() : "MEMBER")
                .status("ACTIVE")
                .effectiveFrom(now)
                .expiresAt(request.getExpiresAt())
                .addedBy(actingAdmin != null ? actingAdmin : "SYSTEM")
                .reason(request.getReason())
                .createdAt(now)
                .build();

        membershipsMap.put(memId, membership);
        recalculateActiveMemberCounts();

        if (membershipRepository != null) {
            LocalDateTime exp = null;
            if (request.getExpiresAt() != null) {
                try {
                    exp = LocalDateTime.ofInstant(Instant.parse(request.getExpiresAt()), ZoneOffset.UTC);
                } catch (Exception ignored) {}
            }
            SupportTeamMembershipEntity entity = SupportTeamMembershipEntity.builder()
                    .membershipId(memId)
                    .teamId(teamId)
                    .userId(request.getUserId())
                    .userEmail(request.getUserEmail().trim())
                    .teamRole(membership.getTeamRole())
                    .status(membership.getStatus())
                    .effectiveFrom(LocalDateTime.now())
                    .expiresAt(exp)
                    .addedBy(membership.getAddedBy())
                    .reason(request.getReason())
                    .build();
            membershipRepository.save(entity);
        }

        logAudit("MEMBERSHIP", memId, teamId, request.getUserId(), "MEMBER_ADDED", "NONE", "ACTIVE", actingAdmin, request.getReason());
        return membership;
    }

    @Override
    public Optional<SupportTeamMembershipDto> updateMemberStatus(String teamId, String membershipId, UpdateTeamMemberStatusRequest request, String actingAdmin) {
        SupportTeamMembershipDto membership = membershipsMap.get(membershipId);
        if (membership == null || !membership.getTeamId().equals(teamId)) {
            return Optional.empty();
        }

        String currentStatus = membership.getStatus();
        String newStatus = request.getNewStatus().trim().toUpperCase();

        if ("REMOVED".equalsIgnoreCase(currentStatus)) {
            throw new IllegalStateException("Cannot change status of a REMOVED membership (terminal state)");
        }

        if (!List.of("ACTIVE", "SUSPENDED", "REMOVED").contains(newStatus)) {
            throw new IllegalArgumentException("Invalid membership status: " + newStatus);
        }

        membership.setStatus(newStatus);
        recalculateActiveMemberCounts();

        if (membershipRepository != null) {
            membershipRepository.findByMembershipId(membershipId).ifPresent(entity -> {
                entity.setStatus(newStatus);
                membershipRepository.save(entity);
            });
        }

        logAudit("MEMBERSHIP", membershipId, teamId, membership.getUserId(), "MEMBER_STATUS_CHANGED", currentStatus, newStatus, actingAdmin, request.getReason());
        return Optional.of(membership);
    }

    @Override
    public List<SupportTeamAuditLogDto> getTeamAuditHistory(String teamId) {
        synchronized (auditLogList) {
            return auditLogList.stream()
                    .filter(a -> a.getTeamId().equals(teamId))
                    .sorted(Comparator.comparing(SupportTeamAuditLogDto::getTimestamp).reversed())
                    .toList();
        }
    }

    @Override
    public List<SupportTeamMembershipDto> getUserTeamMemberships(Long userId) {
        if (userId == null) return Collections.emptyList();
        return membershipsMap.values().stream()
                .filter(m -> m.getUserId().equals(userId))
                .sorted(Comparator.comparing(SupportTeamMembershipDto::getCreatedAt).reversed())
                .toList();
    }

    @Override
    public boolean isUserMemberOfTeam(Long userId, String teamId) {
        if (userId == null || teamId == null) return false;
        return membershipsMap.values().stream().anyMatch(m ->
                m.getUserId().equals(userId) &&
                m.getTeamId().equals(teamId) &&
                "ACTIVE".equalsIgnoreCase(m.getStatus()) &&
                !isExpired(m.getExpiresAt())
        );
    }

    @Override
    public boolean canUserAccessTeamScope(Long userId, String teamId) {
        if (userId == null || teamId == null) return false;
        SupportTeamDto team = teamsMap.get(teamId);
        if (team == null || !"ACTIVE".equalsIgnoreCase(team.getStatus())) {
            return false;
        }

        // Check if user is an active member of this team
        if (!isUserMemberOfTeam(userId, teamId)) {
            return false;
        }

        // Check if user has an active support role assignment in Module 16
        List<SupportRoleAssignmentDto> assignments = supportIdentityService.getAssignments("ACTIVE", null, null);
        List<SupportRoleAssignmentDto> userAssignments = assignments.stream()
                .filter(a -> a.getUserId().equals(userId))
                .toList();

        if (userAssignments.isEmpty()) {
            return false;
        }

        // If team is GLOBAL, user must possess a GLOBAL role assignment
        if ("GLOBAL".equalsIgnoreCase(team.getScopeType())) {
            return userAssignments.stream().anyMatch(a -> "GLOBAL".equalsIgnoreCase(a.getScopeType()));
        }

        // If team is COMPANY, user must possess a GLOBAL role assignment OR a COMPANY assignment matching team.scopeId
        if ("COMPANY".equalsIgnoreCase(team.getScopeType())) {
            return userAssignments.stream().anyMatch(a ->
                    "GLOBAL".equalsIgnoreCase(a.getScopeType()) ||
                    ("COMPANY".equalsIgnoreCase(a.getScopeType()) && Objects.equals(a.getScopeId(), team.getScopeId()))
            );
        }

        return false;
    }

    private void logAudit(String entityType, String entityId, String teamId, Long userId, String action, String prevState, String newState, String actingAdmin, String reason) {
        SupportTeamAuditLogDto audit = SupportTeamAuditLogDto.builder()
                .auditId("AUD-TM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .teamId(teamId)
                .userId(userId)
                .action(action)
                .previousState(prevState)
                .newState(newState)
                .actingAdmin(actingAdmin != null ? actingAdmin : "SYSTEM")
                .reason(reason != null ? reason : "Administrative mutation")
                .timestamp(Instant.now().toString())
                .build();

        synchronized (auditLogList) {
            auditLogList.add(0, audit);
        }

        if (teamAuditLogRepository != null) {
            SupportTeamAuditLogEntity auditEntity = SupportTeamAuditLogEntity.builder()
                    .auditId(audit.getAuditId())
                    .entityType(entityType)
                    .entityId(entityId)
                    .teamId(teamId)
                    .userId(userId)
                    .action(action)
                    .previousState(prevState)
                    .newState(newState)
                    .actingAdmin(actingAdmin != null ? actingAdmin : "SYSTEM")
                    .reason(reason != null ? reason : "Administrative mutation")
                    .build();
            teamAuditLogRepository.save(auditEntity);
        }
    }
}

