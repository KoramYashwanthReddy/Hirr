package com.hyrrapp.modules.support.workload.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import com.hyrrapp.modules.support.workload.dto.UpdateAvailabilityRequest;
import com.hyrrapp.modules.support.workload.dto.UpdateCapacityRequest;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class AgentAvailabilityServiceImpl implements AgentAvailabilityService {

    private static final Logger log = LoggerFactory.getLogger(AgentAvailabilityServiceImpl.class);

    private static final Set<String> ACTIVE_STATUSES = Set.of(
            "OPEN", "IN_PROGRESS", "PENDING_CUSTOMER", "WAITING_EXTERNAL"
    );

    private static final Set<String> VALID_AVAILABILITY_STATES = Set.of(
            "AVAILABLE", "BUSY", "AWAY", "OFFLINE"
    );

    private final ObjectMapper objectMapper;
    private final SupportTicketService supportTicketService;

    private final Map<Long, AgentAvailabilityDto> availabilitiesByAgent = new ConcurrentHashMap<>();
    private final List<Map<String, Object>> availabilityHistory = new CopyOnWriteArrayList<>();

    public AgentAvailabilityServiceImpl(ObjectMapper objectMapper, @Lazy SupportTicketService supportTicketService) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-workload-availability-skills-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("initialAgentProfiles")) {
                        for (JsonNode node : root.get("initialAgentProfiles")) {
                            Long userId = node.get("userId").asLong();
                            String displayName = node.get("displayName").asText();
                            String email = node.get("email").asText();
                            String role = node.get("role").asText();
                            String companyScope = node.get("companyScope").asText("GLOBAL");
                            String status = node.get("status").asText("AVAILABLE");
                            String statusReason = node.has("statusReason") ? node.get("statusReason").asText() : "";
                            int maxCapacity = node.has("maxCapacity") ? node.get("maxCapacity").asInt() : 5;

                            AgentAvailabilityDto dto = new AgentAvailabilityDto(
                                    userId, displayName, email, role, companyScope,
                                    status, statusReason, maxCapacity, 0, maxCapacity,
                                    Instant.now(), userId, 1L
                            );
                            availabilitiesByAgent.put(userId, dto);
                        }
                    }
                }
            }
            log.info("Initialized AgentAvailabilityService with {} agent profiles", availabilitiesByAgent.size());
        } catch (Exception e) {
            log.error("Failed to load support workload catalog profiles", e);
        }
    }

    @Override
    public AgentAvailabilityDto getAgentAvailability(Long agentUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        AgentAvailabilityDto dto = availabilitiesByAgent.get(agentUserId);
        if (dto == null) {
            // Default on-the-fly profile if none exists
            dto = new AgentAvailabilityDto(
                    agentUserId, "Agent #" + agentUserId, "agent" + agentUserId + "@hyrrapp.com",
                    "ROLE_SUPPORT_AGENT", "GLOBAL", "AVAILABLE", "Online",
                    5, 0, 5, Instant.now(), agentUserId, 1L
            );
            availabilitiesByAgent.put(agentUserId, dto);
        }
        return enrichWithLiveWorkload(dto);
    }

    @Override
    public List<AgentAvailabilityDto> getAllAgentAvailabilities(String companyScope) {
        return availabilitiesByAgent.values().stream()
                .filter(a -> {
                    if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
                        return true;
                    }
                    return "GLOBAL".equalsIgnoreCase(a.getCompanyScope()) || companyScope.equalsIgnoreCase(a.getCompanyScope());
                })
                .map(this::enrichWithLiveWorkload)
                .sorted(Comparator.comparing(AgentAvailabilityDto::getDisplayName))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized AgentAvailabilityDto updateMyAvailability(Long agentUserId, UpdateAvailabilityRequest request) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        if (request == null || request.getStatus() == null || request.getStatus().isBlank()) {
            throw new BadRequestException("Availability status is required");
        }
        String normalizedStatus = request.getStatus().trim().toUpperCase();
        if (!VALID_AVAILABILITY_STATES.contains(normalizedStatus)) {
            throw new BadRequestException("Invalid availability status: " + request.getStatus());
        }

        AgentAvailabilityDto existing = getAgentAvailability(agentUserId);
        String prevStatus = existing.getStatus();

        existing.setStatus(normalizedStatus);
        existing.setStatusReason(request.getStatusReason() != null ? request.getStatusReason().trim() : "");
        existing.setLastUpdatedAt(Instant.now());
        existing.setUpdatedByUserId(agentUserId);
        existing.setVersion(existing.getVersion() != null ? existing.getVersion() + 1 : 1L);

        recordHistory(agentUserId, prevStatus, normalizedStatus, request.getStatusReason(), agentUserId);
        return enrichWithLiveWorkload(existing);
    }

    @Override
    public synchronized AgentAvailabilityDto updateAgentAvailability(Long agentUserId, UpdateAvailabilityRequest request, Long managerUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        if (request == null || request.getStatus() == null || request.getStatus().isBlank()) {
            throw new BadRequestException("Availability status is required");
        }
        String normalizedStatus = request.getStatus().trim().toUpperCase();
        if (!VALID_AVAILABILITY_STATES.contains(normalizedStatus)) {
            throw new BadRequestException("Invalid availability status: " + request.getStatus());
        }

        AgentAvailabilityDto existing = getAgentAvailability(agentUserId);
        String prevStatus = existing.getStatus();

        existing.setStatus(normalizedStatus);
        existing.setStatusReason(request.getStatusReason() != null ? request.getStatusReason().trim() : "Updated by manager");
        existing.setLastUpdatedAt(Instant.now());
        existing.setUpdatedByUserId(managerUserId);
        existing.setVersion(existing.getVersion() != null ? existing.getVersion() + 1 : 1L);

        recordHistory(agentUserId, prevStatus, normalizedStatus, request.getStatusReason(), managerUserId);
        return enrichWithLiveWorkload(existing);
    }

    @Override
    public synchronized AgentAvailabilityDto updateAgentCapacity(Long agentUserId, UpdateCapacityRequest request, Long managerUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        if (request == null || request.getMaxCapacity() == null) {
            throw new BadRequestException("Max capacity is required");
        }
        if (request.getMaxCapacity() < 1 || request.getMaxCapacity() > 50) {
            throw new BadRequestException("Max capacity must be between 1 and 50");
        }

        AgentAvailabilityDto existing = getAgentAvailability(agentUserId);
        existing.setMaxCapacity(request.getMaxCapacity());
        existing.setLastUpdatedAt(Instant.now());
        existing.setUpdatedByUserId(managerUserId);
        existing.setVersion(existing.getVersion() != null ? existing.getVersion() + 1 : 1L);

        recordHistory(agentUserId, existing.getStatus(), existing.getStatus(), "Capacity changed to " + request.getMaxCapacity(), managerUserId);
        return enrichWithLiveWorkload(existing);
    }

    private AgentAvailabilityDto enrichWithLiveWorkload(AgentAvailabilityDto dto) {
        int activeCount = 0;
        try {
            if (supportTicketService != null) {
                List<TicketDto> tickets = supportTicketService.getAllTickets();
                if (tickets != null) {
                    activeCount = (int) tickets.stream()
                            .filter(t -> dto.getUserId().equals(t.getAssignedAgentId()))
                            .filter(t -> t.getStatus() != null && ACTIVE_STATUSES.contains(t.getStatus().toUpperCase()))
                            .count();
                }
            }
        } catch (Exception e) {
            log.warn("Could not derive active ticket count for agent {}", dto.getUserId(), e);
        }

        int maxCap = dto.getMaxCapacity() > 0 ? dto.getMaxCapacity() : 5;
        int remaining = Math.max(0, maxCap - activeCount);

        dto.setActiveTicketsCount(activeCount);
        dto.setRemainingCapacity(remaining);
        return dto;
    }

    private void recordHistory(Long agentUserId, String prevStatus, String newStatus, String reason, Long actorUserId) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("agentUserId", agentUserId);
        entry.put("previousStatus", prevStatus);
        entry.put("newStatus", newStatus);
        entry.put("reason", reason);
        entry.put("actorUserId", actorUserId);
        entry.put("createdAt", Instant.now());
        availabilityHistory.add(entry);
    }
}

