package com.hyrrapp.modules.support.workload.service.impl;

import com.hyrrapp.modules.support.department.dto.SupportDepartmentDto;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import com.hyrrapp.modules.support.workload.service.CapacityPlanningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CapacityPlanningServiceImpl implements CapacityPlanningService {

    private final AgentAvailabilityService availabilityService;
    private final AgentSkillService skillService;
    private final AgentWorkloadService workloadService;
    private final SupportTicketService ticketService;
    private final SupportQueueService queueService;
    private final SupportTeamService teamService;
    private final SupportDepartmentService departmentService;

    private static final Set<String> ACTIVE_STATUSES = Set.of(
            "OPEN", "IN_PROGRESS", "PENDING_CUSTOMER", "PENDING_INTERNAL", "WAITING", "ESCALATED"
    );

    @Override
    @Transactional(readOnly = true)
    public CapacityPlanningSummaryDto getCapacityOverview(String companyScope) {
        List<AgentAvailabilityDto> allAvailabilities = availabilityService.getAllAgentAvailabilities(companyScope);
        List<TicketDto> allTickets = getScopedTickets(companyScope);

        int totalAgents = allAvailabilities.size();
        int available = 0;
        int busy = 0;
        int awayOffline = 0;
        int totalCapacity = 0;
        int totalWorkload = 0;
        int overloadedCount = 0;

        for (AgentAvailabilityDto a : allAvailabilities) {
            String status = a.getStatus() != null ? a.getStatus().toUpperCase() : "OFFLINE";
            if ("AVAILABLE".equals(status)) available++;
            else if ("BUSY".equals(status)) busy++;
            else awayOffline++;

            AgentWorkloadDto wl = workloadService.getAgentWorkload(a.getUserId());
            int cap = wl.getMaxCapacity() > 0 ? wl.getMaxCapacity() : 5;
            totalCapacity += cap;
            totalWorkload += wl.getActiveTicketCount();

            if (wl.getActiveTicketCount() >= cap || wl.getUtilizationPercent() >= 100.0) {
                overloadedCount++;
            }
        }

        int remainingCapacity = Math.max(0, totalCapacity - totalWorkload);
        double overallUtil = totalCapacity > 0 ? Math.round(((double) totalWorkload / totalCapacity) * 1000.0) / 10.0 : 0.0;

        int unassigned = (int) allTickets.stream()
                .filter(t -> t.getStatus() != null && ACTIVE_STATUSES.contains(t.getStatus().toUpperCase()))
                .filter(t -> t.getAssignedAgentId() == null)
                .count();

        List<QueueCapacityOverviewDto> queues = getQueueCapacities(null, companyScope);
        int shortageCount = (int) queues.stream().filter(QueueCapacityOverviewDto::isCapacityShortage).count();

        return CapacityPlanningSummaryDto.builder()
                .totalActiveAgents(totalAgents)
                .availableAgents(available)
                .busyAgents(busy)
                .awayOfflineAgents(awayOffline)
                .totalConfiguredCapacity(totalCapacity)
                .totalActiveWorkload(totalWorkload)
                .totalRemainingCapacity(remainingCapacity)
                .overallUtilizationPercentage(overallUtil)
                .overloadedAgentsCount(overloadedCount)
                .capacityShortageQueuesCount(shortageCount)
                .unassignedBacklogCount(unassigned)
                .calculatedAt(Instant.now())
                .scopeType(isGlobal(companyScope) ? "GLOBAL" : "TENANT")
                .scopeId(companyScope)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentCapacityDetailDto> getAgentCapacities(String teamId, String departmentId, Boolean overloadedOnly, String companyScope) {
        List<AgentAvailabilityDto> allAvailabilities = availabilityService.getAllAgentAvailabilities(companyScope);
        List<AgentCapacityDetailDto> details = new ArrayList<>();

        for (AgentAvailabilityDto a : allAvailabilities) {
            AgentWorkloadDto wl = workloadService.getAgentWorkload(a.getUserId());
            int cap = wl.getMaxCapacity() > 0 ? wl.getMaxCapacity() : 5;
            int load = wl.getActiveTicketCount();
            int remaining = Math.max(0, cap - load);
            double util = wl.getUtilizationPercent();
            boolean isOverloaded = load >= cap || util >= 100.0;

            if (overloadedOnly != null && overloadedOnly && !isOverloaded) {
                continue;
            }

            var skills = skillService.getAgentSkills(a.getUserId()).stream()
                    .filter(s -> "VERIFIED".equalsIgnoreCase(s.getVerificationStatus()))
                    .map(s -> s.getSkillCode() + " (" + s.getProficiencyLevel() + ")")
                    .collect(Collectors.toList());

            details.add(AgentCapacityDetailDto.builder()
                    .agentUserId(a.getUserId())
                    .name(a.getDisplayName())
                    .email(a.getEmail())
                    .teamId(teamId != null ? teamId : "STM-PRIMARY")
                    .teamName(wl.getRole() != null ? wl.getRole() : "Support Specialist")
                    .departmentId(departmentId != null ? departmentId : "DEPT-CUSTOMER-SUPPORT")
                    .departmentName("Support Operations")
                    .availabilityStatus(a.getStatus() != null ? a.getStatus() : "OFFLINE")
                    .maxCapacity(cap)
                    .activeWorkload(load)
                    .remainingCapacity(remaining)
                    .utilizationPercentage(util)
                    .overloaded(isOverloaded)
                    .verifiedSkills(skills)
                    .assignedQueues(wl.getAssignedQueues())
                    .build());
        }

        // Sort by utilization descending (most utilized first)
        details.sort(Comparator.comparing(AgentCapacityDetailDto::getUtilizationPercentage, Comparator.reverseOrder()));
        return details;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamCapacityOverviewDto> getTeamCapacities(String departmentId, String companyScope) {
        List<SupportTeamDto> teams = teamService.getTeams(null, null, null);
        if (departmentId != null && !departmentId.isBlank()) {
            teams = teams.stream().filter(t -> departmentId.equalsIgnoreCase(t.getDepartmentId())).collect(Collectors.toList());
        }

        List<TicketDto> allTickets = getScopedTickets(companyScope);
        Map<String, String> deptMap = departmentService.listDepartments(null, null, null).stream()
                .collect(Collectors.toMap(SupportDepartmentDto::getDepartmentId, SupportDepartmentDto::getName, (a, b) -> a));

        List<TeamCapacityOverviewDto> results = new ArrayList<>();

        for (SupportTeamDto t : teams) {
            List<TicketDto> teamTickets = allTickets.stream()
                    .filter(tk -> tk.getStatus() != null && ACTIVE_STATUSES.contains(tk.getStatus().toUpperCase()))
                    .filter(tk -> t.getTeamId().equalsIgnoreCase(tk.getAssignedTeamId()))
                    .collect(Collectors.toList());

            int memberCount = 0;
            int availableCount = 0;
            int totalCap = 0;
            int overloadedCount = 0;

            try {
                var members = teamService.getTeamMembers(t.getTeamId(), "ACTIVE");
                memberCount = members != null ? members.size() : 0;
                if (members != null) {
                    for (var m : members) {
                        try {
                            AgentAvailabilityDto av = availabilityService.getAgentAvailability(m.getUserId());
                            if ("AVAILABLE".equalsIgnoreCase(av.getStatus())) availableCount++;
                            int cap = av.getMaxCapacity() > 0 ? av.getMaxCapacity() : 5;
                            totalCap += cap;
                            AgentWorkloadDto wl = workloadService.getAgentWorkload(m.getUserId());
                            if (wl.getActiveTicketCount() >= cap || wl.getUtilizationPercent() >= 100.0) {
                                overloadedCount++;
                            }
                        } catch (Exception ex) {
                            totalCap += 5;
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not fetch team members for {}: {}", t.getTeamId(), ex.getMessage());
            }

            int activeLoad = teamTickets.size();
            int remaining = Math.max(0, totalCap - activeLoad);
            double util = totalCap > 0 ? Math.round(((double) activeLoad / totalCap) * 1000.0) / 10.0 : 0.0;

            String status = "NORMAL";
            if (memberCount == 0 || availableCount == 0) status = "SHORTAGE";
            else if (util >= 100.0 || overloadedCount > 0) status = "CRITICAL_OVERLOAD";
            else if (util >= 80.0) status = "ELEVATED";

            int unassigned = (int) teamTickets.stream().filter(tk -> tk.getAssignedAgentId() == null).count();

            results.add(TeamCapacityOverviewDto.builder()
                    .teamId(t.getTeamId())
                    .teamName(t.getName())
                    .departmentId(t.getDepartmentId())
                    .departmentName(t.getDepartmentId() != null ? deptMap.getOrDefault(t.getDepartmentId(), t.getDepartmentId()) : "General")
                    .totalAgents(memberCount)
                    .availableAgents(availableCount)
                    .totalCapacity(totalCap)
                    .activeWorkload(activeLoad)
                    .remainingCapacity(remaining)
                    .utilizationPercentage(util)
                    .overloadedCount(overloadedCount)
                    .unassignedBacklogCount(unassigned)
                    .capacityStatus(status)
                    .build());
        }

        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueCapacityOverviewDto> getQueueCapacities(String departmentId, String companyScope) {
        List<SupportQueueDto> queues = queueService.getAllQueues(companyScope, null);
        if (departmentId != null && !departmentId.isBlank()) {
            queues = queues.stream().filter(q -> departmentId.equalsIgnoreCase(q.getDepartmentId())).collect(Collectors.toList());
        }

        List<TicketDto> allTickets = getScopedTickets(companyScope);
        Map<String, String> deptMap = departmentService.listDepartments(null, null, null).stream()
                .collect(Collectors.toMap(SupportDepartmentDto::getDepartmentId, SupportDepartmentDto::getName, (a, b) -> a));
        Map<String, String> teamMap = teamService.getTeams(null, null, null).stream()
                .collect(Collectors.toMap(SupportTeamDto::getTeamId, SupportTeamDto::getName, (a, b) -> a));

        List<QueueCapacityOverviewDto> results = new ArrayList<>();

        for (SupportQueueDto q : queues) {
            List<TicketDto> qTickets = allTickets.stream()
                    .filter(tk -> tk.getStatus() != null && ACTIVE_STATUSES.contains(tk.getStatus().toUpperCase()))
                    .filter(tk -> q.getQueueId().equalsIgnoreCase(tk.getAssignedQueueId()))
                    .collect(Collectors.toList());

            int waitingBacklog = (int) qTickets.stream().filter(tk -> tk.getAssignedAgentId() == null).count();
            int activeAssigned = (int) qTickets.stream().filter(tk -> tk.getAssignedAgentId() != null).count();

            int eligibleCount = q.getMemberCount();
            int availableCount = 0;
            int totalCap = eligibleCount * 5;

            try {
                var queueMembers = queueService.getQueueMembers(q.getQueueId());
                if (queueMembers != null && !queueMembers.isEmpty()) {
                    eligibleCount = queueMembers.size();
                    totalCap = 0;
                    for (var m : queueMembers) {
                        try {
                            AgentAvailabilityDto av = availabilityService.getAgentAvailability(m.getUserId());
                            if ("AVAILABLE".equalsIgnoreCase(av.getStatus())) availableCount++;
                            totalCap += (av.getMaxCapacity() > 0 ? av.getMaxCapacity() : 5);
                        } catch (Exception ex) {
                            totalCap += 5;
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Error checking members for queue {}: {}", q.getQueueId(), ex.getMessage());
            }

            double util = totalCap > 0 ? Math.round(((double) qTickets.size() / totalCap) * 1000.0) / 10.0 : 0.0;

            boolean shortage = false;
            String shortageReason = null;

            if (eligibleCount == 0) {
                shortage = true;
                shortageReason = "No specialists assigned to queue";
            } else if (availableCount == 0 && waitingBacklog > 0) {
                shortage = true;
                shortageReason = "All specialists currently away or offline";
            } else if (totalCap > 0 && qTickets.size() >= totalCap) {
                shortage = true;
                shortageReason = "Queue active load exceeds total specialist capacity";
            } else if (waitingBacklog >= 15) {
                shortage = true;
                shortageReason = "Unassigned backlog critical (" + waitingBacklog + " pending)";
            }

            results.add(QueueCapacityOverviewDto.builder()
                    .queueId(q.getQueueId())
                    .queueName(q.getName())
                    .departmentId(q.getDepartmentId())
                    .departmentName(q.getDepartmentId() != null ? deptMap.getOrDefault(q.getDepartmentId(), q.getDepartmentId()) : "General")
                    .teamId(q.getTeamId())
                    .teamName(q.getTeamId() != null ? teamMap.getOrDefault(q.getTeamId(), q.getTeamId()) : "General Support")
                    .specialistRoleRequirement(q.getSpecialistRoleRequirement() != null ? q.getSpecialistRoleRequirement() : "ANY")
                    .waitingBacklogCount(waitingBacklog)
                    .assignedActiveCount(activeAssigned)
                    .eligibleAgentCount(eligibleCount)
                    .availableAgentCount(availableCount)
                    .capacityUtilizationPercentage(util)
                    .capacityShortage(shortage)
                    .shortageReason(shortageReason)
                    .build());
        }

        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueCapacityOverviewDto> getCapacityShortages(String companyScope) {
        return getQueueCapacities(null, companyScope).stream()
                .filter(QueueCapacityOverviewDto::isCapacityShortage)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private List<TicketDto> getScopedTickets(String companyScope) {
        List<TicketDto> allTickets = ticketService.getAllTickets();
        if (allTickets == null) return Collections.emptyList();
        if (isGlobal(companyScope)) {
            return allTickets;
        }
        return allTickets.stream()
                .filter(t -> t.getCompanyId() != null && t.getCompanyId().equalsIgnoreCase(companyScope))
                .collect(Collectors.toList());
    }

    private boolean isGlobal(String scope) {
        return scope == null || scope.isBlank() || "GLOBAL".equalsIgnoreCase(scope);
    }
}
