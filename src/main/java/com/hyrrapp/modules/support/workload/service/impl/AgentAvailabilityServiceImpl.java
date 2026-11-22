package com.hyrrapp.modules.support.workload.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import com.hyrrapp.modules.support.workload.dto.UpdateAvailabilityRequest;
import com.hyrrapp.modules.support.workload.dto.UpdateCapacityRequest;
import com.hyrrapp.modules.support.workload.entity.AgentAvailabilityEntity;
import com.hyrrapp.modules.support.workload.entity.AgentAvailabilityHistoryEntity;
import com.hyrrapp.modules.support.workload.repository.AgentAvailabilityHistoryRepository;
import com.hyrrapp.modules.support.workload.repository.AgentAvailabilityRepository;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.core.io.ClassPathResource;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class AgentAvailabilityServiceImpl implements AgentAvailabilityService {

    private static final Logger log = LoggerFactory.getLogger(AgentAvailabilityServiceImpl.class);
    private static final Set<String> ACTIVE_STATUSES = Set.of("OPEN", "IN_PROGRESS", "PENDING_CUSTOMER", "WAITING_EXTERNAL");
    private static final Set<String> VALID_AVAILABILITY_STATES = Set.of("AVAILABLE", "BUSY", "AWAY", "OFFLINE");

    private final SupportTicketService supportTicketService;
    private final SupportTicketRepository ticketRepository;
    private final ObjectMapper objectMapper;
    private final AgentAvailabilityRepository availabilityRepository;
    private final AgentAvailabilityHistoryRepository historyRepository;
    private final UserRepository userRepository;

    // Only used by direct, repository-free unit-test construction. Spring always injects repositories.
    private final Map<Long, AgentAvailabilityDto> testAvailabilities = new ConcurrentHashMap<>();
    private final List<Map<String, Object>> testHistory = new CopyOnWriteArrayList<>();

    @Autowired
    public AgentAvailabilityServiceImpl(ObjectMapper objectMapper, @Lazy SupportTicketService supportTicketService,
            AgentAvailabilityRepository availabilityRepository,
            AgentAvailabilityHistoryRepository historyRepository, UserRepository userRepository,
            SupportTicketRepository ticketRepository) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.availabilityRepository = availabilityRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
    }

    public AgentAvailabilityServiceImpl(ObjectMapper objectMapper, @Lazy SupportTicketService supportTicketService) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.availabilityRepository = null;
        this.historyRepository = null;
        this.userRepository = null;
        this.ticketRepository = null;
    }

    public AgentAvailabilityServiceImpl(ObjectMapper objectMapper, @Lazy SupportTicketService supportTicketService,
            AgentAvailabilityRepository availabilityRepository,
            AgentAvailabilityHistoryRepository historyRepository) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.availabilityRepository = availabilityRepository;
        this.historyRepository = historyRepository;
        this.userRepository = null;
        this.ticketRepository = null;
    }

    /** Loads catalog fixtures only for repository-free unit tests; Spring production uses persisted opt-in state. */
    @PostConstruct
    public void init() {
        if (availabilityRepository != null) return;
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-workload-availability-skills-catalog.json");
            if (!resource.exists()) return;
            try (InputStream input = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(input);
                for (JsonNode node : root.path("initialAgentProfiles")) {
                    Long userId = node.path("userId").asLong();
                    int capacity = node.path("maxCapacity").asInt(5);
                    AgentAvailabilityDto fixture = new AgentAvailabilityDto(userId, node.path("displayName").asText(),
                            node.path("email").asText(), node.path("role").asText(), node.path("companyScope").asText("GLOBAL"),
                            node.path("status").asText("OFFLINE"), node.path("statusReason").asText(""),
                            capacity, 0, capacity, Instant.now(), userId, 1L);
                    testAvailabilities.put(userId, fixture);
                }
            }
        } catch (Exception e) {
            log.warn("Unable to load test-only support availability fixtures", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AgentAvailabilityDto getAgentAvailability(Long agentUserId) {
        if (agentUserId == null) throw new BadRequestException("Agent user ID is required");
        AgentAvailabilityDto dto;
        if (availabilityRepository != null) {
            dto = availabilityRepository.findById(agentUserId).map(this::toDto).orElseGet(() -> newDefaultProfile(agentUserId));
        } else {
            dto = testAvailabilities.getOrDefault(agentUserId, newDefaultProfile(agentUserId));
        }
        return enrichWithLiveWorkload(dto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentAvailabilityDto> getAllAgentAvailabilities(String companyScope) {
        List<AgentAvailabilityDto> profiles;
        if (availabilityRepository != null) {
            profiles = availabilityRepository.findAllByOrderByDisplayNameAscAgentUserIdAsc().stream().map(this::toDto).toList();
        } else {
            profiles = new ArrayList<>(testAvailabilities.values());
        }
        return profiles.stream()
                .filter(profile -> companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)
                        || "GLOBAL".equalsIgnoreCase(profile.getCompanyScope())
                        || companyScope.equalsIgnoreCase(profile.getCompanyScope()))
                .map(this::enrichWithLiveWorkload)
                .sorted(Comparator.comparing(AgentAvailabilityDto::getDisplayName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(AgentAvailabilityDto::getUserId))
                .toList();
    }

    @Override
    @Transactional
    public synchronized AgentAvailabilityDto updateMyAvailability(Long agentUserId, UpdateAvailabilityRequest request) {
        validateAgentId(agentUserId);
        String status = normalizeAvailability(request);
        AgentAvailabilityDto existing = availabilityForUpdate(agentUserId);
        String previousStatus = existing.getStatus();
        existing.setStatus(status);
        existing.setStatusReason(trimReason(request.getStatusReason()));
        existing.setLastUpdatedAt(Instant.now());
        existing.setUpdatedByUserId(agentUserId);
        existing.setVersion(existing.getVersion() == null ? 1L : existing.getVersion() + 1L);
        saveAvailability(existing);
        recordHistory(agentUserId, previousStatus, status, request.getStatusReason(), agentUserId);
        return enrichWithLiveWorkload(existing);
    }

    @Override
    @Transactional
    public synchronized AgentAvailabilityDto updateAgentAvailability(Long agentUserId, UpdateAvailabilityRequest request, Long managerUserId) {
        validateAgentId(agentUserId);
        String status = normalizeAvailability(request);
        AgentAvailabilityDto existing = availabilityForUpdate(agentUserId);
        String previousStatus = existing.getStatus();
        existing.setStatus(status);
        existing.setStatusReason(trimReason(request.getStatusReason()) == null ? "Updated by manager" : trimReason(request.getStatusReason()));
        existing.setLastUpdatedAt(Instant.now());
        existing.setUpdatedByUserId(managerUserId);
        existing.setVersion(existing.getVersion() == null ? 1L : existing.getVersion() + 1L);
        saveAvailability(existing);
        recordHistory(agentUserId, previousStatus, status, request.getStatusReason(), managerUserId);
        return enrichWithLiveWorkload(existing);
    }

    @Override
    @Transactional
    public synchronized AgentAvailabilityDto updateAgentCapacity(Long agentUserId, UpdateCapacityRequest request, Long managerUserId) {
        validateAgentId(agentUserId);
        if (request == null || request.getMaxCapacity() == null) throw new BadRequestException("Max capacity is required");
        if (request.getMaxCapacity() < 1 || request.getMaxCapacity() > 50) {
            throw new BadRequestException("Max capacity must be between 1 and 50");
        }
        AgentAvailabilityDto existing = availabilityForUpdate(agentUserId);
        existing.setMaxCapacity(request.getMaxCapacity());
        existing.setLastUpdatedAt(Instant.now());
        existing.setUpdatedByUserId(managerUserId);
        existing.setVersion(existing.getVersion() == null ? 1L : existing.getVersion() + 1L);
        saveAvailability(existing);
        recordHistory(agentUserId, existing.getStatus(), existing.getStatus(), request.getReason(), managerUserId);
        return enrichWithLiveWorkload(existing);
    }

    private void validateAgentId(Long agentUserId) {
        if (agentUserId == null) throw new BadRequestException("Agent user ID is required");
    }

    private String normalizeAvailability(UpdateAvailabilityRequest request) {
        if (request == null || request.getStatus() == null || request.getStatus().isBlank()) {
            throw new BadRequestException("Availability status is required");
        }
        String status = request.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!VALID_AVAILABILITY_STATES.contains(status)) throw new BadRequestException("Invalid availability status: " + request.getStatus());
        return status;
    }

    private String trimReason(String reason) {
        if (reason == null || reason.isBlank()) return null;
        String trimmed = reason.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    private AgentAvailabilityDto availabilityForUpdate(Long agentUserId) {
        if (availabilityRepository != null) {
            if (userRepository != null) {
                User user = userRepository.findByIdForUpdate(agentUserId)
                        .filter(User::isEnabled)
                        .orElseThrow(() -> new AccessDeniedException("An active agent account is required"));
                String role = user.getRole() == null ? "" : user.getRole().name();
                if (!role.startsWith("SUPPORT_") && !Set.of("ADMIN", "SUPER_ADMIN").contains(role)) {
                    throw new AccessDeniedException("Only support agents can have availability profiles");
                }
            }
            return availabilityRepository.findById(agentUserId).map(this::toDto).orElseGet(() -> newDefaultProfile(agentUserId));
        }
        return testAvailabilities.getOrDefault(agentUserId, newDefaultProfile(agentUserId));
    }

    private AgentAvailabilityDto newDefaultProfile(Long agentUserId) {
        String name = "Support Agent #" + agentUserId;
        String email = "agent" + agentUserId + "@hyrrapp.com";
        String role = "ROLE_SUPPORT_AGENT";
        if (userRepository != null) {
            User user = userRepository.findById(agentUserId).orElseThrow(() -> new ResourceNotFoundException("Agent account not found"));
            if (!user.isEnabled()) throw new AccessDeniedException("Agent account is inactive");
            name = user.getName() == null || user.getName().isBlank() ? name : user.getName();
            email = user.getEmail();
            role = user.getRole() == null ? role : "ROLE_" + user.getRole().name();
        }
        return new AgentAvailabilityDto(agentUserId, name, email, role, "GLOBAL", "OFFLINE", "Not checked in",
                5, 0, 5, Instant.EPOCH, agentUserId, 0L);
    }

    private void saveAvailability(AgentAvailabilityDto dto) {
        if (availabilityRepository == null) {
            testAvailabilities.put(dto.getUserId(), dto);
            return;
        }
        AgentAvailabilityEntity entity = availabilityRepository.findById(dto.getUserId()).orElseGet(AgentAvailabilityEntity::new);
        entity.setAgentUserId(dto.getUserId());
        entity.setDisplayName(dto.getDisplayName());
        entity.setEmail(dto.getEmail());
        entity.setRole(dto.getRole());
        entity.setCompanyScope(dto.getCompanyScope());
        entity.setStatus(dto.getStatus());
        entity.setStatusReason(dto.getStatusReason());
        entity.setMaxCapacity(dto.getMaxCapacity());
        entity.setLastUpdatedAt(dto.getLastUpdatedAt());
        entity.setUpdatedByUserId(dto.getUpdatedByUserId());
        availabilityRepository.save(entity);
    }

    private AgentAvailabilityDto toDto(AgentAvailabilityEntity entity) {
        return new AgentAvailabilityDto(entity.getAgentUserId(), entity.getDisplayName(), entity.getEmail(), entity.getRole(),
                entity.getCompanyScope(), entity.getStatus(), entity.getStatusReason(), entity.getMaxCapacity(), 0,
                entity.getMaxCapacity(), entity.getLastUpdatedAt(), entity.getUpdatedByUserId(), entity.getVersion());
    }

    private AgentAvailabilityDto enrichWithLiveWorkload(AgentAvailabilityDto dto) {
        int activeCount = 0;
        try {
            if (ticketRepository != null) {
                activeCount = Math.toIntExact(ticketRepository.countActiveByAssignedAgentId(dto.getUserId(), ACTIVE_STATUSES));
            } else if (supportTicketService != null) {
                List<TicketDto> tickets = supportTicketService.getAllTickets();
                if (tickets != null) {
                    activeCount = (int) tickets.stream()
                            .filter(ticket -> dto.getUserId().equals(ticket.getAssignedAgentId()))
                            .filter(ticket -> ticket.getStatus() != null && ACTIVE_STATUSES.contains(ticket.getStatus().toUpperCase(Locale.ROOT)))
                            .count();
                }
            }
        } catch (Exception e) {
            log.warn("Could not derive active ticket count for agent {}", dto.getUserId(), e);
        }
        int maxCapacity = dto.getMaxCapacity() > 0 ? dto.getMaxCapacity() : 5;
        dto.setActiveTicketsCount(activeCount);
        dto.setRemainingCapacity(Math.max(0, maxCapacity - activeCount));
        return dto;
    }

    private void recordHistory(Long agentUserId, String previousStatus, String newStatus, String reason, Long actorUserId) {
        Long actor = actorUserId == null ? agentUserId : actorUserId;
        if (historyRepository == null) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("agentUserId", agentUserId);
            entry.put("previousStatus", previousStatus);
            entry.put("newStatus", newStatus);
            entry.put("reason", trimReason(reason));
            entry.put("actorUserId", actor);
            entry.put("createdAt", Instant.now());
            testHistory.add(entry);
            return;
        }
        AgentAvailabilityHistoryEntity entry = new AgentAvailabilityHistoryEntity();
        entry.setAgentUserId(agentUserId);
        entry.setPreviousStatus(previousStatus);
        entry.setNewStatus(newStatus);
        entry.setReason(trimReason(reason));
        entry.setActorUserId(actor);
        entry.setCreatedAt(Instant.now());
        historyRepository.save(entry);
    }
}
