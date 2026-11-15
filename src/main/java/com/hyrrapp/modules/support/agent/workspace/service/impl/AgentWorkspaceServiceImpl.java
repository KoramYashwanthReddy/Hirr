package com.hyrrapp.modules.support.agent.workspace.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxCountsDto;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxSearchCriteria;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxTicketDto;
import com.hyrrapp.modules.support.agent.workspace.service.AgentWorkspaceService;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentWorkspaceServiceImpl implements AgentWorkspaceService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "updatedat", "createdat", "priority", "severity", "status", "id"
    );

    private final SupportTicketService supportTicketService;
    private final TicketHistoryService ticketHistoryService;
    private final SupportAuthorizationService supportAuthorizationService;

    @Override
    public TicketPageResponse<AgentInboxTicketDto> searchAgentInbox(
            Long agentUserId,
            String agentCompanyScope,
            AgentInboxSearchCriteria criteria,
            boolean isGlobalAdmin) {

        if (criteria == null) {
            criteria = AgentInboxSearchCriteria.builder().build();
        }

        // 1. Fetch authorized tickets within scope
        List<TicketDto> accessible = fetchAccessibleAgentTickets(agentUserId, agentCompanyScope, criteria.getCompanyId(), isGlobalAdmin);

        // 2. Filter by search query (reference, subject, description)
        final String query = criteria.getQuery() != null ? criteria.getQuery().trim().toLowerCase() : null;
        if (query != null && !query.isEmpty()) {
            accessible = accessible.stream()
                    .filter(t -> (t.getPublicReference() != null && t.getPublicReference().toLowerCase().contains(query))
                            || (t.getSubject() != null && t.getSubject().toLowerCase().contains(query))
                            || (t.getDescription() != null && t.getDescription().toLowerCase().contains(query))
                            || (t.getRequesterName() != null && t.getRequesterName().toLowerCase().contains(query)))
                    .collect(Collectors.toList());
        }

        // 3. Filter by Status / View
        final String status = criteria.getStatus() != null ? criteria.getStatus().trim().toUpperCase() : null;
        if (status != null && !status.isEmpty() && !"ALL".equals(status)) {
            if ("WAITING".equals(status)) {
                accessible = accessible.stream()
                        .filter(t -> "WAITING_FOR_CUSTOMER".equalsIgnoreCase(t.getStatus())
                                || "WAITING_FOR_SUPPORT".equalsIgnoreCase(t.getStatus()))
                        .collect(Collectors.toList());
            } else {
                accessible = accessible.stream()
                        .filter(t -> status.equalsIgnoreCase(t.getStatus()))
                        .collect(Collectors.toList());
            }
        }

        // 4. Filter by Priority
        final String priority = criteria.getPriority() != null ? criteria.getPriority().trim().toUpperCase() : null;
        if (priority != null && !priority.isEmpty() && !"ALL".equals(priority)) {
            accessible = accessible.stream()
                    .filter(t -> priority.equalsIgnoreCase(t.getPriority()))
                    .collect(Collectors.toList());
        }

        // 5. Filter by Severity
        final String severity = criteria.getSeverity() != null ? criteria.getSeverity().trim().toUpperCase() : null;
        if (severity != null && !severity.isEmpty() && !"ALL".equals(severity)) {
            accessible = accessible.stream()
                    .filter(t -> severity.equalsIgnoreCase(t.getSeverity()))
                    .collect(Collectors.toList());
        }

        // 6. Filter by Category
        final String category = criteria.getCategory() != null ? criteria.getCategory().trim().toLowerCase() : null;
        if (category != null && !category.isEmpty() && !"ALL".equals(category)) {
            accessible = accessible.stream()
                    .filter(t -> (t.getCategoryCode() != null && t.getCategoryCode().toLowerCase().contains(category))
                            || (t.getCategoryName() != null && t.getCategoryName().toLowerCase().contains(category)))
                    .collect(Collectors.toList());
        }

        // 6b. Filter by Queue ID (Module 32 Integration)
        final String queueId = criteria.getQueueId() != null ? criteria.getQueueId().trim() : null;
        if (queueId != null && !queueId.isEmpty() && !"ALL".equalsIgnoreCase(queueId)) {
            if ("UNQUEUED".equalsIgnoreCase(queueId)) {
                accessible = accessible.stream()
                        .filter(t -> t.getAssignedQueueId() == null || t.getAssignedQueueId().isBlank())
                        .collect(Collectors.toList());
            } else {
                accessible = accessible.stream()
                        .filter(t -> queueId.equalsIgnoreCase(t.getAssignedQueueId()))
                        .collect(Collectors.toList());
            }
        }

        // 6c. Filter by Assigned Agent / Unassigned (Module 33 Integration)
        final Long assignedAgentId = criteria.getAssignedAgentId();
        final Boolean unassignedOnly = criteria.getUnassignedOnly();
        if (Boolean.TRUE.equals(unassignedOnly)) {
            accessible = accessible.stream()
                    .filter(t -> t.getAssignedAgentId() == null)
                    .collect(Collectors.toList());
        } else if (assignedAgentId != null) {
            accessible = accessible.stream()
                    .filter(t -> assignedAgentId.equals(t.getAssignedAgentId()))
                    .collect(Collectors.toList());
        }

        // 7. Filter by Date Range
        Instant dateFrom = criteria.getDateFrom();
        if (dateFrom != null) {
            accessible = accessible.stream()
                    .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(dateFrom))
                    .collect(Collectors.toList());
        }
        Instant dateTo = criteria.getDateTo();
        if (dateTo != null) {
            accessible = accessible.stream()
                    .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isAfter(dateTo))
                    .collect(Collectors.toList());
        }

        // 8. Sorting
        String sortField = criteria.getSortField() != null ? criteria.getSortField().trim().toLowerCase() : "updatedat";
        if (!ALLOWED_SORT_FIELDS.contains(sortField)) {
            throw new BadRequestException("Invalid sort field: " + sortField + ". Allowed fields: " + ALLOWED_SORT_FIELDS);
        }

        String sortDir = criteria.getSortDirection() != null ? criteria.getSortDirection().trim().toUpperCase() : "DESC";
        boolean ascending = "ASC".equals(sortDir);

        Comparator<TicketDto> comparator = resolveComparator(sortField, ascending);
        accessible.sort(comparator);

        // 9. Pagination
        int page = criteria.getPage() != null && criteria.getPage() >= 0 ? criteria.getPage() : 0;
        int size = criteria.getSize() != null && criteria.getSize() > 0 ? Math.min(criteria.getSize(), 100) : 10;

        int totalItems = accessible.size();
        int totalPages = totalItems == 0 ? 1 : (int) Math.ceil((double) totalItems / size);
        int fromIndex = page * size;

        List<AgentInboxTicketDto> pagedItems;
        if (fromIndex >= totalItems) {
            pagedItems = Collections.emptyList();
        } else {
            int toIndex = Math.min(fromIndex + size, totalItems);
            pagedItems = accessible.subList(fromIndex, toIndex).stream()
                    .map(this::mapToInboxTicketDto)
                    .collect(Collectors.toList());
        }

        return TicketPageResponse.<AgentInboxTicketDto>builder()
                .items(pagedItems)
                .page(page)
                .size(size)
                .totalElements(totalItems)
                .totalPages(totalPages)
                .hasPrevious(page > 0)
                .hasNext(page + 1 < totalPages)
                .build();
    }

    @Override
    public AgentInboxCountsDto getInboxCounts(
            Long agentUserId,
            String agentCompanyScope,
            String companyId,
            boolean isGlobalAdmin) {

        List<TicketDto> accessible = fetchAccessibleAgentTickets(agentUserId, agentCompanyScope, companyId, isGlobalAdmin);

        long all = accessible.size();
        long open = 0;
        long inProgress = 0;
        long waiting = 0;
        long resolved = 0;
        long closed = 0;
        long criticalPriority = 0;
        long sev1Count = 0;

        for (TicketDto t : accessible) {
            String s = t.getStatus() != null ? t.getStatus().toUpperCase() : "";
            switch (s) {
                case "OPEN" -> open++;
                case "IN_PROGRESS" -> inProgress++;
                case "WAITING_FOR_CUSTOMER", "WAITING_FOR_SUPPORT" -> waiting++;
                case "RESOLVED" -> resolved++;
                case "CLOSED" -> closed++;
            }

            String p = t.getPriority() != null ? t.getPriority().toUpperCase() : "";
            if ("CRITICAL".equals(p) || "URGENT".equals(p)) {
                criticalPriority++;
            }

            String sev = t.getSeverity() != null ? t.getSeverity().toUpperCase() : "";
            if ("SEV_1".equals(sev)) {
                sev1Count++;
            }
        }

        return AgentInboxCountsDto.builder()
                .all(all)
                .open(open)
                .inProgress(inProgress)
                .waiting(waiting)
                .resolved(resolved)
                .closed(closed)
                .criticalPriority(criticalPriority)
                .sev1Count(sev1Count)
                .build();
    }

    @Override
    public AgentInboxTicketDto getTicketDetail(
            String publicReference,
            Long agentUserId,
            String agentCompanyScope,
            boolean isGlobalAdmin,
            String clientIp) {

        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Public reference is required");
        }
        String normRef = publicReference.trim().toUpperCase();

        TicketDto ticket = supportTicketService.getTicketByReference(normRef, agentUserId, null, true, clientIp);

        // Verify company scope
        if (!isGlobalAdmin && agentCompanyScope != null && !agentCompanyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(agentCompanyScope)) {
            if (ticket.getCompanyId() != null && !agentCompanyScope.equalsIgnoreCase(ticket.getCompanyId())) {
                throw new AccessDeniedException("Agent company scope does not permit accessing tickets for " + ticket.getCompanyId());
            }
        }

        return mapToInboxTicketDto(ticket);
    }

    @Override
    public List<TicketHistoryRecordDto> getTicketHistory(
            String publicReference,
            Long agentUserId,
            String agentCompanyScope,
            boolean isGlobalAdmin) {

        // Enforce authorization first
        getTicketDetail(publicReference, agentUserId, agentCompanyScope, isGlobalAdmin, null);

        if (ticketHistoryService == null) {
            return Collections.emptyList();
        }

        TicketPageResponse<TicketHistoryRecordDto> history =
                ticketHistoryService.getTicketHistory(publicReference, 0, 100, null, agentUserId, null, true);

        return history != null && history.getItems() != null ? history.getItems() : Collections.emptyList();
    }

    private List<TicketDto> fetchAccessibleAgentTickets(
            Long agentUserId,
            String agentCompanyScope,
            String requestedCompanyId,
            boolean isGlobalAdmin) {

        String effectiveScope = isGlobalAdmin ? "GLOBAL" : (agentCompanyScope != null ? agentCompanyScope : "GLOBAL");

        // Enforce tenant boundary on requested companyId
        if (!isGlobalAdmin && agentCompanyScope != null && !agentCompanyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(agentCompanyScope)) {
            if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !agentCompanyScope.equalsIgnoreCase(requestedCompanyId)) {
                throw new AccessDeniedException("Cannot query company outside assigned tenant scope: " + requestedCompanyId);
            }
            requestedCompanyId = agentCompanyScope;
        }

        TicketPageResponse<TicketDto> rawResponse = supportTicketService.getAgentTickets(
                agentUserId, effectiveScope, 0, 10000, null, requestedCompanyId);

        return rawResponse != null && rawResponse.getItems() != null
                ? new ArrayList<>(rawResponse.getItems())
                : new ArrayList<>();
    }

    private AgentInboxTicketDto mapToInboxTicketDto(TicketDto t) {
        String desc = t.getDescription() != null ? t.getDescription().trim() : "";
        String preview = desc.length() > 150 ? desc.substring(0, 147) + "..." : desc;

        return AgentInboxTicketDto.builder()
                .id(t.getId())
                .publicReference(t.getPublicReference())
                .subject(t.getSubject())
                .descriptionPreview(preview)
                .status(t.getStatus())
                .priority(t.getPriority())
                .severity(t.getSeverity())
                .urgency(t.getUrgency())
                .customerImpact(t.getCustomerImpact())
                .categoryId(t.getCategoryId())
                .categoryName(t.getCategoryName() != null ? t.getCategoryName() : t.getCategoryCode())
                .subcategoryId(t.getSubcategoryId())
                .subcategoryName(t.getSubcategoryName() != null ? t.getSubcategoryName() : t.getSubcategoryCode())
                .tags(t.getTags() != null ? t.getTags() : Collections.emptyList())
                .requesterUserId(t.getRequesterUserId())
                .requesterEmail(t.getRequesterEmail())
                .requesterName(t.getRequesterName() != null ? t.getRequesterName() : (t.getRequesterEmail() != null ? t.getRequesterEmail().split("@")[0] : "Customer"))
                .companyId(t.getCompanyId())
                .channel(t.getChannel())
                .resolutionSummary(t.getResolutionSummary())
                .assignedQueueId(t.getAssignedQueueId())
                .assignedQueueName(t.getAssignedQueueName())
                .assignedAgentId(t.getAssignedAgentId())
                .assignedAgentName(t.getAssignedAgentName())
                .assignedAgentEmail(t.getAssignedAgentEmail())
                .assignedAt(t.getAssignedAt())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .version(t.getVersion())
                .build();
    }

    private Comparator<TicketDto> resolveComparator(String sortField, boolean ascending) {
        Comparator<TicketDto> comp = switch (sortField) {
            case "createdat" -> Comparator.comparing(TicketDto::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
            case "priority" -> Comparator.comparingInt(this::priorityRank);
            case "severity" -> Comparator.comparingInt(this::severityRank);
            case "status" -> Comparator.comparing(TicketDto::getStatus, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "id" -> Comparator.comparing(TicketDto::getId, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
        };

        if (!ascending) {
            comp = comp.reversed();
        }

        // Deterministic tie-breaking by id DESC
        return comp.thenComparing(TicketDto::getId, Comparator.reverseOrder());
    }

    private int priorityRank(TicketDto t) {
        String p = t.getPriority() != null ? t.getPriority().toUpperCase() : "NORMAL";
        return switch (p) {
            case "CRITICAL" -> 5;
            case "URGENT" -> 4;
            case "HIGH" -> 3;
            case "NORMAL" -> 2;
            case "LOW" -> 1;
            default -> 0;
        };
    }

    private int severityRank(TicketDto t) {
        String s = t.getSeverity() != null ? t.getSeverity().toUpperCase() : "SEV_3";
        return switch (s) {
            case "SEV_1" -> 4;
            case "SEV_2" -> 3;
            case "SEV_3" -> 2;
            case "SEV_4" -> 1;
            default -> 0;
        };
    }
}
