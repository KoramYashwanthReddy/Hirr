package com.hyrrapp.modules.support.queue.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.queue.dto.AddQueueMemberRequest;
import com.hyrrapp.modules.support.queue.dto.CreateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.dto.QueueMembershipDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.dto.UpdateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class SupportQueueServiceImpl implements SupportQueueService {

    private static final Logger log = LoggerFactory.getLogger(SupportQueueServiceImpl.class);

    private final ObjectMapper objectMapper;

    // Concurrently safe in-memory repositories
    private final Map<String, SupportQueueDto> queuesById = new ConcurrentHashMap<>();
    private final Map<String, List<QueueMembershipDto>> membershipsByQueueId = new ConcurrentHashMap<>();
    private final Map<String, Integer> ticketCountsByQueueId = new ConcurrentHashMap<>();

    public SupportQueueServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-queue-routing-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    JsonNode queuesNode = root.get("queues");
                    if (queuesNode != null && queuesNode.isArray()) {
                        for (JsonNode qNode : queuesNode) {
                            String queueId = qNode.path("queueId").asText();
                            String name = qNode.path("name").asText();
                            String description = qNode.path("description").asText("");
                            String scopeType = qNode.path("scopeType").asText("GLOBAL");
                            String companyId = qNode.hasNonNull("companyId") ? qNode.get("companyId").asText() : null;
                            boolean enabled = qNode.path("enabled").asBoolean(true);
                            boolean isDefault = qNode.path("isDefault").asBoolean(false);

                            List<String> categories = new ArrayList<>();
                            if (qNode.has("supportedCategories") && qNode.get("supportedCategories").isArray()) {
                                for (JsonNode c : qNode.get("supportedCategories")) {
                                    categories.add(c.asText());
                                }
                            }

                            List<String> roles = new ArrayList<>();
                            if (qNode.has("allowedRoles") && qNode.get("allowedRoles").isArray()) {
                                for (JsonNode r : qNode.get("allowedRoles")) {
                                    roles.add(r.asText());
                                }
                            }

                            SupportQueueDto queue = new SupportQueueDto(
                                    queueId,
                                    name,
                                    description,
                                    scopeType,
                                    companyId,
                                    enabled,
                                    isDefault,
                                    categories,
                                    roles,
                                    0,
                                    0,
                                    Instant.now(),
                                    Instant.now(),
                                    1L
                            );

                            if (qNode.has("departmentId")) {
                                queue.setDepartmentId(qNode.get("departmentId").asText());
                            } else {
                                queue.setDepartmentId(resolveDefaultDepartmentId(queueId));
                            }

                            if (qNode.has("teamId")) {
                                queue.setTeamId(qNode.get("teamId").asText());
                            } else {
                                queue.setTeamId(resolveDefaultTeamId(queueId));
                            }

                            if (qNode.has("specialistRoleRequirement")) {
                                queue.setSpecialistRoleRequirement(qNode.get("specialistRoleRequirement").asText());
                            } else {
                                queue.setSpecialistRoleRequirement(resolveDefaultRoleRequirement(queueId));
                            }

                            queuesById.put(queueId, queue);
                            membershipsByQueueId.putIfAbsent(queueId, new CopyOnWriteArrayList<>());
                            ticketCountsByQueueId.putIfAbsent(queueId, 0);
                        }
                    }
                }
            }

            // Seed initial demo memberships
            seedDefaultMemberships();

            log.info("Initialized {} support queues from catalog", queuesById.size());
        } catch (Exception e) {
            log.error("Failed to initialize support queues from catalog", e);
        }
    }

    private void seedDefaultMemberships() {
        // Add sample support agent (userId: 101L, agent@hyrrapp.com) to General Intake and Tech Escalations
        addInternalMembership("QUEUE-GENERAL-INTAKE", 101L, "agent@hyrrapp.com", "Sarah Agent", "AGENT");
        addInternalMembership("QUEUE-TECHNICAL-ESCALATIONS", 101L, "agent@hyrrapp.com", "Sarah Agent", "SPECIALIST");
        addInternalMembership("QUEUE-BILLING-FINANCE", 102L, "finance.support@hyrrapp.com", "Bob Billing", "AGENT");
        addInternalMembership("QUEUE-ACCOUNT-VERIFICATION", 103L, "security.support@hyrrapp.com", "Alice Security", "SPECIALIST");
        addInternalMembership("QUEUE-VIP-HIGH-IMPACT", 100L, "admin@hyrrapp.com", "Super Admin", "LEAD");
    }

    private void addInternalMembership(String queueId, Long userId, String email, String name, String role) {
        if (!queuesById.containsKey(queueId)) return;
        List<QueueMembershipDto> list = membershipsByQueueId.computeIfAbsent(queueId, k -> new CopyOnWriteArrayList<>());
        QueueMembershipDto dto = new QueueMembershipDto(
                "MEM-" + UUID.randomUUID().toString().substring(0, 8),
                queueId,
                userId,
                email,
                name,
                role,
                true,
                100L,
                Instant.now()
        );
        list.add(dto);
        SupportQueueDto queue = queuesById.get(queueId);
        if (queue != null) {
            queue.setMemberCount(list.size());
        }
    }

    @Override
    public List<SupportQueueDto> getAllQueues(String companyId, Boolean enabledOnly) {
        return queuesById.values().stream()
                .filter(q -> {
                    if (Boolean.TRUE.equals(enabledOnly) && !q.isEnabled()) {
                        return false;
                    }
                    if (companyId != null && !companyId.isBlank()) {
                        // Return GLOBAL queues or queues matching this specific companyId
                        return "GLOBAL".equalsIgnoreCase(q.getScopeType()) || companyId.equalsIgnoreCase(q.getCompanyId());
                    }
                    return true;
                })
                .sorted(Comparator.comparing(SupportQueueDto::getQueueId))
                .map(this::enrichQueueCounts)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<SupportQueueDto> getQueueById(String queueId) {
        if (queueId == null) return Optional.empty();
        SupportQueueDto q = queuesById.get(queueId);
        return Optional.ofNullable(q != null ? enrichQueueCounts(q) : null);
    }

    @Override
    public SupportQueueDto getDefaultQueue() {
        return queuesById.values().stream()
                .filter(SupportQueueDto::isDefault)
                .filter(SupportQueueDto::isEnabled)
                .findFirst()
                .map(this::enrichQueueCounts)
                .orElseGet(() -> {
                    // Fallback to first available enabled queue
                    return queuesById.values().stream()
                            .filter(SupportQueueDto::isEnabled)
                            .findFirst()
                            .map(this::enrichQueueCounts)
                            .orElse(null);
                });
    }

    @Override
    public synchronized SupportQueueDto createQueue(CreateSupportQueueRequest request, Long actorUserId) {
        if (request.getQueueId() == null || request.getQueueId().isBlank()) {
            throw new IllegalArgumentException("Queue ID cannot be empty");
        }
        if (queuesById.containsKey(request.getQueueId())) {
            throw new IllegalArgumentException("Queue ID '" + request.getQueueId() + "' already exists");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Queue name cannot be empty");
        }

        String scope = request.getScopeType() != null ? request.getScopeType().toUpperCase() : "GLOBAL";
        if (!"GLOBAL".equals(scope) && !"COMPANY".equals(scope)) {
            throw new IllegalArgumentException("Scope type must be GLOBAL or COMPANY");
        }

        if ("COMPANY".equals(scope) && (request.getCompanyId() == null || request.getCompanyId().isBlank())) {
            throw new IllegalArgumentException("Company ID is required for COMPANY scoped queues");
        }

        boolean isDef = Boolean.TRUE.equals(request.getIsDefault());
        if (isDef) {
            // Unset previous default
            queuesById.values().forEach(q -> q.setDefault(false));
        }

        SupportQueueDto queue = new SupportQueueDto(
                request.getQueueId().trim(),
                request.getName().trim(),
                request.getDescription() != null ? request.getDescription().trim() : "",
                scope,
                "COMPANY".equals(scope) ? request.getCompanyId().trim() : null,
                request.getEnabled() == null || request.getEnabled(),
                isDef,
                request.getSupportedCategories() != null ? request.getSupportedCategories() : List.of("ALL"),
                request.getAllowedRoles() != null ? request.getAllowedRoles() : List.of("ROLE_SUPPORT_AGENT"),
                0,
                0,
                Instant.now(),
                Instant.now(),
                1L
        );

        queue.setDepartmentId(request.getDepartmentId() != null ? request.getDepartmentId() : resolveDefaultDepartmentId(queue.getQueueId()));
        queue.setTeamId(request.getTeamId() != null ? request.getTeamId() : resolveDefaultTeamId(queue.getQueueId()));
        queue.setSpecialistRoleRequirement(request.getSpecialistRoleRequirement() != null ? request.getSpecialistRoleRequirement() : resolveDefaultRoleRequirement(queue.getQueueId()));

        queuesById.put(queue.getQueueId(), queue);
        membershipsByQueueId.putIfAbsent(queue.getQueueId(), new CopyOnWriteArrayList<>());
        ticketCountsByQueueId.putIfAbsent(queue.getQueueId(), 0);

        log.info("Created support queue {} by user {}", queue.getQueueId(), actorUserId);
        return enrichQueueCounts(queue);
    }

    @Override
    public synchronized SupportQueueDto updateQueue(String queueId, UpdateSupportQueueRequest request, Long actorUserId) {
        SupportQueueDto existing = queuesById.get(queueId);
        if (existing == null) {
            throw new NoSuchElementException("Queue '" + queueId + "' not found");
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            existing.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription().trim());
        }
        if (request.getSupportedCategories() != null) {
            existing.setSupportedCategories(request.getSupportedCategories());
        }
        if (request.getAllowedRoles() != null) {
            existing.setAllowedRoles(request.getAllowedRoles());
        }
        if (request.getDepartmentId() != null) {
            existing.setDepartmentId(request.getDepartmentId());
        }
        if (request.getTeamId() != null) {
            existing.setTeamId(request.getTeamId());
        }
        if (request.getSpecialistRoleRequirement() != null) {
            existing.setSpecialistRoleRequirement(request.getSpecialistRoleRequirement());
        }

        if (request.getIsDefault() != null) {
            if (request.getIsDefault()) {
                queuesById.values().forEach(q -> q.setDefault(false));
                existing.setDefault(true);
            } else if (existing.isDefault()) {
                throw new IllegalStateException("Cannot unset default flag without designating another default queue");
            }
        }

        if (request.getEnabled() != null) {
            if (!request.getEnabled() && existing.isDefault()) {
                throw new IllegalStateException("Cannot disable the default system queue");
            }
            existing.setEnabled(request.getEnabled());
        }

        existing.setUpdatedAt(Instant.now());
        existing.setVersion(existing.getVersion() + 1);

        log.info("Updated support queue {} by user {}", queueId, actorUserId);
        return enrichQueueCounts(existing);
    }

    @Override
    public synchronized void deleteOrDisableQueue(String queueId, Long actorUserId) {
        SupportQueueDto existing = queuesById.get(queueId);
        if (existing == null) {
            throw new NoSuchElementException("Queue '" + queueId + "' not found");
        }
        if (existing.isDefault()) {
            throw new IllegalStateException("Cannot delete or disable the default system queue");
        }

        // Soft-disable rather than hard delete to preserve referential integrity of historic tickets
        existing.setEnabled(false);
        existing.setUpdatedAt(Instant.now());
        log.info("Disabled support queue {} by user {}", queueId, actorUserId);
    }

    @Override
    public List<QueueMembershipDto> getQueueMembers(String queueId) {
        if (!queuesById.containsKey(queueId)) {
            throw new NoSuchElementException("Queue '" + queueId + "' not found");
        }
        return membershipsByQueueId.getOrDefault(queueId, Collections.emptyList()).stream()
                .filter(QueueMembershipDto::isActive)
                .collect(Collectors.toList());
    }

    @Override
    public synchronized QueueMembershipDto addQueueMember(String queueId, AddQueueMemberRequest request, Long actorUserId) {
        if (!queuesById.containsKey(queueId)) {
            throw new NoSuchElementException("Queue '" + queueId + "' not found");
        }
        if (request.getUserId() == null) {
            throw new IllegalArgumentException("User ID is required");
        }

        List<QueueMembershipDto> members = membershipsByQueueId.computeIfAbsent(queueId, k -> new CopyOnWriteArrayList<>());
        for (QueueMembershipDto existing : members) {
            if (existing.getUserId().equals(request.getUserId()) && existing.isActive()) {
                throw new IllegalArgumentException("User is already an active member of queue '" + queueId + "'");
            }
        }

        QueueMembershipDto dto = new QueueMembershipDto(
                "MEM-" + UUID.randomUUID().toString().substring(0, 8),
                queueId,
                request.getUserId(),
                request.getUserEmail(),
                request.getUserName(),
                request.getRole() != null ? request.getRole() : "AGENT",
                true,
                actorUserId,
                Instant.now()
        );

        members.add(dto);
        SupportQueueDto q = queuesById.get(queueId);
        if (q != null) {
            q.setMemberCount((int) members.stream().filter(QueueMembershipDto::isActive).count());
        }

        log.info("Added user {} to queue {} by actor {}", request.getUserId(), queueId, actorUserId);
        return dto;
    }

    @Override
    public synchronized void removeQueueMember(String queueId, Long userId, Long actorUserId) {
        if (!queuesById.containsKey(queueId)) {
            throw new NoSuchElementException("Queue '" + queueId + "' not found");
        }

        List<QueueMembershipDto> members = membershipsByQueueId.getOrDefault(queueId, Collections.emptyList());
        boolean found = false;
        for (QueueMembershipDto m : members) {
            if (m.getUserId().equals(userId) && m.isActive()) {
                m.setActive(false);
                found = true;
            }
        }

        if (!found) {
            throw new NoSuchElementException("User " + userId + " is not an active member of queue '" + queueId + "'");
        }

        SupportQueueDto q = queuesById.get(queueId);
        if (q != null) {
            q.setMemberCount((int) members.stream().filter(QueueMembershipDto::isActive).count());
        }

        log.info("Deactivated membership of user {} in queue {} by actor {}", userId, queueId, actorUserId);
    }

    @Override
    public boolean isUserMemberOfQueue(String queueId, Long userId) {
        if (queueId == null || userId == null) return false;
        List<QueueMembershipDto> members = membershipsByQueueId.get(queueId);
        if (members == null) return false;
        return members.stream().anyMatch(m -> m.isActive() && m.getUserId().equals(userId));
    }

    @Override
    public List<SupportQueueDto> getQueuesForUser(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<SupportQueueDto> result = new ArrayList<>();
        for (Map.Entry<String, List<QueueMembershipDto>> entry : membershipsByQueueId.entrySet()) {
            boolean isMember = entry.getValue().stream().anyMatch(m -> m.isActive() && m.getUserId().equals(userId));
            if (isMember) {
                SupportQueueDto q = queuesById.get(entry.getKey());
                if (q != null && q.isEnabled()) {
                    result.add(enrichQueueCounts(q));
                }
            }
        }
        return result;
    }

    @Override
    public void recordTicketCountDelta(String queueId, int delta) {
        if (queueId == null) return;
        ticketCountsByQueueId.compute(queueId, (k, v) -> Math.max(0, (v == null ? 0 : v) + delta));
    }

    private SupportQueueDto enrichQueueCounts(SupportQueueDto queue) {
        List<QueueMembershipDto> members = membershipsByQueueId.get(queue.getQueueId());
        int memberCount = members != null ? (int) members.stream().filter(QueueMembershipDto::isActive).count() : 0;
        int ticketCount = ticketCountsByQueueId.getOrDefault(queue.getQueueId(), 0);
        queue.setMemberCount(memberCount);
        queue.setActiveTicketCount(ticketCount);
        return queue;
    }

    private String resolveDefaultDepartmentId(String queueId) {
        if (queueId == null) return "DEPT-CUSTOMER-SUPPORT";
        switch (queueId) {
            case "QUEUE-TECHNICAL-ESCALATIONS": return "DEPT-TECHNICAL-OPERATIONS";
            case "QUEUE-BILLING-FINANCE": return "DEPT-BILLING-OPERATIONS";
            case "QUEUE-ACCOUNT-VERIFICATION": return "DEPT-TRUST-SAFETY";
            case "QUEUE-ENTERPRISE-ACME": return "DEPT-CUSTOMER-SUCCESS";
            case "QUEUE-VIP-HIGH-IMPACT": return "DEPT-ESCALATIONS";
            default: return "DEPT-CUSTOMER-SUPPORT";
        }
    }

    private String resolveDefaultTeamId(String queueId) {
        if (queueId == null) return "STM-GLOBAL-TIER1";
        switch (queueId) {
            case "QUEUE-TECHNICAL-ESCALATIONS": return "STM-TECH-ESCALATIONS";
            case "QUEUE-BILLING-FINANCE": return "STM-BILLING-OPERATIONS";
            case "QUEUE-ACCOUNT-VERIFICATION": return "STM-GLOBAL-TIER1";
            case "QUEUE-ENTERPRISE-ACME": return "STM-ACME-DEDICATED";
            case "QUEUE-VIP-HIGH-IMPACT": return "STM-TECH-ESCALATIONS";
            default: return "STM-GLOBAL-TIER1";
        }
    }

    private String resolveDefaultRoleRequirement(String queueId) {
        if (queueId == null) return "MEMBER";
        switch (queueId) {
            case "QUEUE-VIP-HIGH-IMPACT": return "LEAD";
            case "QUEUE-TECHNICAL-ESCALATIONS":
            case "QUEUE-BILLING-FINANCE":
            case "QUEUE-ACCOUNT-VERIFICATION": return "SPECIALIST";
            default: return "MEMBER";
        }
    }
}

