package com.hyrrapp.modules.support.department.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.department.dto.*;
import com.hyrrapp.modules.support.department.entity.SupportDepartmentEntity;
import com.hyrrapp.modules.support.department.repository.SupportDepartmentRepository;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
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
public class SupportDepartmentServiceImpl implements SupportDepartmentService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, SupportDepartmentDto> departmentsMap = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private SupportDepartmentRepository departmentRepository;

    private final SupportTeamService supportTeamService;
    private final SupportQueueService supportQueueService;

    @Autowired
    public SupportDepartmentServiceImpl(
            @Lazy SupportTeamService supportTeamService,
            @Lazy SupportQueueService supportQueueService) {
        this.supportTeamService = supportTeamService;
        this.supportQueueService = supportQueueService;
    }

    @PostConstruct
    public void init() {
        loadCatalogDepartments();
        syncWithDatabase();
    }

    private void loadCatalogDepartments() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-team-queue-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    Map<String, Object> map = objectMapper.readValue(is, new TypeReference<>() {});
                    List<Map<String, Object>> depts = (List<Map<String, Object>>) map.get("departments");
                    if (depts != null) {
                        for (Map<String, Object> d : depts) {
                            String deptId = (String) d.get("departmentId");
                            String code = (String) d.get("code");
                            String name = (String) d.get("name");
                            String desc = (String) d.get("description");
                            String status = (String) d.getOrDefault("status", "ACTIVE");
                            String managerEmail = (String) d.get("managerEmail");
                            String scopeType = (String) d.getOrDefault("scopeType", "GLOBAL");

                            SupportDepartmentDto dto = SupportDepartmentDto.builder()
                                    .departmentId(deptId)
                                    .code(code)
                                    .name(name)
                                    .description(desc)
                                    .status(status)
                                    .parentDepartmentId(null)
                                    .managerUserId(101L)
                                    .managerEmail(managerEmail)
                                    .scopeType(scopeType)
                                    .scopeId(null)
                                    .createdBy("SYSTEM_BOOTSTRAP")
                                    .updatedBy("SYSTEM_BOOTSTRAP")
                                    .createdAt(Instant.now().toString())
                                    .updatedAt(Instant.now().toString())
                                    .version(0L)
                                    .build();
                            departmentsMap.put(deptId, dto);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load departments from catalog: {}", e.getMessage());
        }

        if (departmentsMap.isEmpty()) {
            registerDefaultDepartments();
        }
        log.info("Initialized SupportDepartmentService with {} departments", departmentsMap.size());
    }

    private void registerDefaultDepartments() {
        departmentsMap.put("DEPT-CUSTOMER-SUPPORT", SupportDepartmentDto.builder()
                .departmentId("DEPT-CUSTOMER-SUPPORT").code("CUSTOMER_SUPPORT").name("General Customer Support")
                .description("Primary customer care and inquiry triage").status("ACTIVE").managerEmail("lead.support@hyrrapp.com")
                .scopeType("GLOBAL").createdBy("SYSTEM_BOOTSTRAP").version(0L).build());
        departmentsMap.put("DEPT-TECHNICAL-OPERATIONS", SupportDepartmentDto.builder()
                .departmentId("DEPT-TECHNICAL-OPERATIONS").code("TECHNICAL_OPERATIONS").name("Technical Support & Engineering Escalations")
                .description("Second-tier technical debugging").status("ACTIVE").managerEmail("specialist.tech@hyrrapp.com")
                .scopeType("GLOBAL").createdBy("SYSTEM_BOOTSTRAP").version(0L).build());
        departmentsMap.put("DEPT-BILLING-OPERATIONS", SupportDepartmentDto.builder()
                .departmentId("DEPT-BILLING-OPERATIONS").code("BILLING_OPERATIONS").name("Billing, Payments & Financial Operations")
                .description("Subscription billing and payments").status("ACTIVE").managerEmail("admin@hyrrapp.com")
                .scopeType("GLOBAL").createdBy("SYSTEM_BOOTSTRAP").version(0L).build());
    }

    private void syncWithDatabase() {
        if (departmentRepository != null) {
            try {
                List<SupportDepartmentEntity> dbEntities = departmentRepository.findAll();
                for (SupportDepartmentEntity e : dbEntities) {
                    departmentsMap.put(e.getDepartmentId(), toDto(e));
                }
            } catch (Exception e) {
                log.debug("Database department sync deferred: {}", e.getMessage());
            }
        }
    }

    @Override
    public List<SupportDepartmentDto> listDepartments(String status, String scopeType, String search) {
        return departmentsMap.values().stream()
                .filter(d -> status == null || status.isBlank() || d.getStatus().equalsIgnoreCase(status))
                .filter(d -> scopeType == null || scopeType.isBlank() || d.getScopeType().equalsIgnoreCase(scopeType))
                .filter(d -> search == null || search.isBlank() ||
                        d.getName().toLowerCase().contains(search.toLowerCase()) ||
                        d.getCode().toLowerCase().contains(search.toLowerCase()) ||
                        (d.getDescription() != null && d.getDescription().toLowerCase().contains(search.toLowerCase())))
                .map(this::enrichDepartmentMetrics)
                .sorted(Comparator.comparing(SupportDepartmentDto::getName))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<SupportDepartmentDto> getDepartmentById(String departmentId) {
        SupportDepartmentDto dto = departmentsMap.get(departmentId);
        if (dto == null) {
            // Check by code fallback
            dto = departmentsMap.values().stream()
                    .filter(d -> d.getCode().equalsIgnoreCase(departmentId))
                    .findFirst()
                    .orElse(null);
        }
        return Optional.ofNullable(dto).map(this::enrichDepartmentMetrics);
    }

    @Override
    public Optional<SupportDepartmentDto> getDepartmentByCode(String code) {
        return departmentsMap.values().stream()
                .filter(d -> d.getCode().equalsIgnoreCase(code))
                .findFirst()
                .map(this::enrichDepartmentMetrics);
    }

    @Override
    public SupportDepartmentDto createDepartment(CreateDepartmentRequest request, String actingAdmin) {
        String code = request.getCode().trim().toUpperCase();

        // Validate code uniqueness
        boolean codeExists = departmentsMap.values().stream().anyMatch(d -> d.getCode().equalsIgnoreCase(code));
        if (codeExists) {
            throw new IllegalArgumentException("A support department with code '" + code + "' already exists");
        }

        // Validate name uniqueness within scope
        String scopeType = request.getScopeType() != null ? request.getScopeType().toUpperCase() : "GLOBAL";
        boolean nameExists = departmentsMap.values().stream().anyMatch(d ->
                d.getName().equalsIgnoreCase(request.getName().trim()) &&
                d.getScopeType().equalsIgnoreCase(scopeType) &&
                Objects.equals(d.getScopeId(), request.getScopeId())
        );
        if (nameExists) {
            throw new IllegalArgumentException("A support department with name '" + request.getName() + "' already exists in scope " + scopeType);
        }

        // Validate parent department if provided
        if (request.getParentDepartmentId() != null && !request.getParentDepartmentId().isBlank()) {
            SupportDepartmentDto parent = departmentsMap.get(request.getParentDepartmentId());
            if (parent == null || !"ACTIVE".equalsIgnoreCase(parent.getStatus())) {
                throw new IllegalArgumentException("Specified parent department '" + request.getParentDepartmentId() + "' does not exist or is not active");
            }
        }

        String departmentId = "DEPT-" + code.replace('_', '-');
        if (departmentsMap.containsKey(departmentId)) {
            departmentId = "DEPT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }

        String now = Instant.now().toString();

        SupportDepartmentDto dto = SupportDepartmentDto.builder()
                .departmentId(departmentId)
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription().trim())
                .status("ACTIVE")
                .parentDepartmentId(request.getParentDepartmentId())
                .managerUserId(request.getManagerUserId())
                .managerEmail(request.getManagerEmail())
                .scopeType(scopeType)
                .scopeId(request.getScopeId())
                .createdBy(actingAdmin)
                .updatedBy(actingAdmin)
                .createdAt(now)
                .updatedAt(now)
                .version(0L)
                .build();

        departmentsMap.put(departmentId, dto);

        if (departmentRepository != null) {
            try {
                SupportDepartmentEntity entity = toEntity(dto);
                departmentRepository.save(entity);
            } catch (Exception e) {
                log.warn("Database persist deferred for department {}: {}", departmentId, e.getMessage());
            }
        }

        log.info("Created support department: {} ({}) by {}", dto.getName(), departmentId, actingAdmin);
        return enrichDepartmentMetrics(dto);
    }

    @Override
    public Optional<SupportDepartmentDto> updateDepartment(String departmentId, UpdateDepartmentRequest request, String actingAdmin) {
        SupportDepartmentDto existing = departmentsMap.get(departmentId);
        if (existing == null) {
            return Optional.empty();
        }

        // Validate name uniqueness within scope
        boolean nameExists = departmentsMap.values().stream().anyMatch(d ->
                !d.getDepartmentId().equals(departmentId) &&
                d.getName().equalsIgnoreCase(request.getName().trim()) &&
                d.getScopeType().equalsIgnoreCase(existing.getScopeType()) &&
                Objects.equals(d.getScopeId(), existing.getScopeId())
        );
        if (nameExists) {
            throw new IllegalArgumentException("A support department with name '" + request.getName() + "' already exists in scope " + existing.getScopeType());
        }

        // Validate parent department
        if (request.getParentDepartmentId() != null && !request.getParentDepartmentId().isBlank()) {
            if (request.getParentDepartmentId().equals(departmentId)) {
                throw new IllegalArgumentException("A department cannot be its own parent");
            }
            SupportDepartmentDto parent = departmentsMap.get(request.getParentDepartmentId());
            if (parent == null || !"ACTIVE".equalsIgnoreCase(parent.getStatus())) {
                throw new IllegalArgumentException("Specified parent department does not exist or is not active");
            }
        }

        existing.setName(request.getName().trim());
        existing.setDescription(request.getDescription().trim());
        existing.setParentDepartmentId(request.getParentDepartmentId());
        existing.setManagerUserId(request.getManagerUserId());
        existing.setManagerEmail(request.getManagerEmail());
        existing.setUpdatedBy(actingAdmin);
        existing.setUpdatedAt(Instant.now().toString());
        existing.setVersion(existing.getVersion() + 1);

        if (departmentRepository != null) {
            try {
                departmentRepository.findByDepartmentId(departmentId).ifPresent(entity -> {
                    entity.setName(existing.getName());
                    entity.setDescription(existing.getDescription());
                    entity.setParentDepartmentId(existing.getParentDepartmentId());
                    entity.setManagerUserId(existing.getManagerUserId());
                    entity.setManagerEmail(existing.getManagerEmail());
                    entity.setUpdatedBy(actingAdmin);
                    departmentRepository.save(entity);
                });
            } catch (Exception e) {
                log.warn("Database update deferred for department {}: {}", departmentId, e.getMessage());
            }
        }

        log.info("Updated support department {} by {}", departmentId, actingAdmin);
        return Optional.of(enrichDepartmentMetrics(existing));
    }

    @Override
    public Optional<SupportDepartmentDto> updateDepartmentStatus(String departmentId, UpdateDepartmentStatusRequest request, String actingAdmin) {
        SupportDepartmentDto existing = departmentsMap.get(departmentId);
        if (existing == null) {
            return Optional.empty();
        }

        String targetStatus = request.getStatus().toUpperCase();

        if ("INACTIVE".equalsIgnoreCase(targetStatus) && "ACTIVE".equalsIgnoreCase(existing.getStatus())) {
            // Safety Invariant: Check if active teams exist
            List<SupportTeamDto> activeTeams = getDepartmentTeams(departmentId).stream()
                    .filter(t -> "ACTIVE".equalsIgnoreCase(t.getStatus()))
                    .collect(Collectors.toList());

            if (!activeTeams.isEmpty()) {
                throw new IllegalStateException("Cannot deactivate department '" + existing.getName() + "' while it contains " +
                        activeTeams.size() + " active support team(s). Reassign or deactivate teams first.");
            }

            // Check if active queues exist
            List<SupportQueueDto> activeQueues = getDepartmentQueues(departmentId).stream()
                    .filter(SupportQueueDto::isEnabled)
                    .collect(Collectors.toList());

            if (!activeQueues.isEmpty()) {
                throw new IllegalStateException("Cannot deactivate department '" + existing.getName() + "' while it contains " +
                        activeQueues.size() + " active queue(s). Reassign or disable queues first.");
            }
        }

        existing.setStatus(targetStatus);
        existing.setUpdatedBy(actingAdmin);
        existing.setUpdatedAt(Instant.now().toString());
        existing.setVersion(existing.getVersion() + 1);

        if (departmentRepository != null) {
            try {
                departmentRepository.findByDepartmentId(departmentId).ifPresent(entity -> {
                    entity.setStatus(targetStatus);
                    entity.setUpdatedBy(actingAdmin);
                    departmentRepository.save(entity);
                });
            } catch (Exception e) {
                log.warn("Database status update deferred for department {}: {}", departmentId, e.getMessage());
            }
        }

        log.info("Transitioned support department {} status to {} by {}. Reason: {}", departmentId, targetStatus, actingAdmin, request.getReason());
        return Optional.of(enrichDepartmentMetrics(existing));
    }

    @Override
    public DepartmentSummaryDto getSummary() {
        int total = departmentsMap.size();
        int active = (int) departmentsMap.values().stream().filter(d -> "ACTIVE".equalsIgnoreCase(d.getStatus())).count();
        int inactive = total - active;

        int totalTeams = 0;
        int totalQueues = 0;
        Map<String, Integer> teamsByDept = new HashMap<>();

        for (SupportDepartmentDto d : departmentsMap.values()) {
            List<SupportTeamDto> teams = getDepartmentTeams(d.getDepartmentId());
            teamsByDept.put(d.getDepartmentId(), teams.size());
            totalTeams += teams.size();
            totalQueues += getDepartmentQueues(d.getDepartmentId()).size();
        }

        return DepartmentSummaryDto.builder()
                .totalDepartments(total)
                .activeDepartments(active)
                .inactiveDepartments(inactive)
                .totalTeams(totalTeams)
                .totalQueues(totalQueues)
                .teamsByDepartment(teamsByDept)
                .build();
    }

    @Override
    public List<SupportTeamDto> getDepartmentTeams(String departmentId) {
        if (supportTeamService == null) return Collections.emptyList();
        SupportDepartmentDto dept = departmentsMap.get(departmentId);
        String code = dept != null ? dept.getCode() : departmentId;

        try {
            return supportTeamService.getTeams(null, null, null).stream()
                    .filter(t -> (t.getDepartment() != null && (t.getDepartment().equalsIgnoreCase(code) || t.getDepartment().equalsIgnoreCase(departmentId))))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @Override
    public List<SupportQueueDto> getDepartmentQueues(String departmentId) {
        if (supportQueueService == null) return Collections.emptyList();
        try {
            return supportQueueService.getAllQueues(null, false).stream()
                    .filter(q -> departmentId.equalsIgnoreCase(getQueueDepartmentId(q)))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String getQueueDepartmentId(SupportQueueDto queue) {
        // Queue to department mapping resolution
        if (queue.getQueueId() == null) return null;
        switch (queue.getQueueId()) {
            case "QUEUE-GENERAL-INTAKE": return "DEPT-CUSTOMER-SUPPORT";
            case "QUEUE-TECHNICAL-ESCALATIONS": return "DEPT-TECHNICAL-OPERATIONS";
            case "QUEUE-BILLING-FINANCE": return "DEPT-BILLING-OPERATIONS";
            case "QUEUE-ACCOUNT-VERIFICATION": return "DEPT-TRUST-SAFETY";
            case "QUEUE-VIP-HIGH-IMPACT": return "DEPT-ESCALATIONS";
            case "QUEUE-ENTERPRISE-ACME": return "DEPT-CUSTOMER-SUCCESS";
            default: return null;
        }
    }

    private SupportDepartmentDto enrichDepartmentMetrics(SupportDepartmentDto dto) {
        List<SupportTeamDto> teams = getDepartmentTeams(dto.getDepartmentId());
        int teamCount = teams.size();
        int memberCount = teams.stream().mapToInt(SupportTeamDto::getActiveMemberCount).sum();
        int queueCount = getDepartmentQueues(dto.getDepartmentId()).size();

        return SupportDepartmentDto.builder()
                .departmentId(dto.getDepartmentId())
                .code(dto.getCode())
                .name(dto.getName())
                .description(dto.getDescription())
                .status(dto.getStatus())
                .parentDepartmentId(dto.getParentDepartmentId())
                .managerUserId(dto.getManagerUserId())
                .managerEmail(dto.getManagerEmail())
                .scopeType(dto.getScopeType())
                .scopeId(dto.getScopeId())
                .teamCount(teamCount)
                .queueCount(queueCount)
                .activeMemberCount(memberCount)
                .createdBy(dto.getCreatedBy())
                .updatedBy(dto.getUpdatedBy())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .version(dto.getVersion())
                .build();
    }

    private SupportDepartmentDto toDto(SupportDepartmentEntity entity) {
        return SupportDepartmentDto.builder()
                .departmentId(entity.getDepartmentId())
                .code(entity.getCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .parentDepartmentId(entity.getParentDepartmentId())
                .managerUserId(entity.getManagerUserId())
                .managerEmail(entity.getManagerEmail())
                .scopeType(entity.getScopeType() != null ? entity.getScopeType().name() : "GLOBAL")
                .scopeId(entity.getScopeId())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC).toString() : null)
                .updatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(ZoneOffset.UTC).toString() : null)
                .version(entity.getVersion())
                .build();
    }

    private SupportDepartmentEntity toEntity(SupportDepartmentDto dto) {
        return SupportDepartmentEntity.builder()
                .departmentId(dto.getDepartmentId())
                .code(dto.getCode())
                .name(dto.getName())
                .description(dto.getDescription())
                .status(dto.getStatus())
                .parentDepartmentId(dto.getParentDepartmentId())
                .managerUserId(dto.getManagerUserId())
                .managerEmail(dto.getManagerEmail())
                .scopeType(dto.getScopeType() != null ? SupportScopeType.valueOf(dto.getScopeType()) : SupportScopeType.GLOBAL)
                .scopeId(dto.getScopeId())
                .createdBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "SYSTEM")
                .updatedBy(dto.getUpdatedBy() != null ? dto.getUpdatedBy() : "SYSTEM")
                .version(dto.getVersion() != null ? dto.getVersion() : 0L)
                .build();
    }
}

