package com.hyrrapp.modules.support.customer.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.customer.dto.*;
import com.hyrrapp.modules.support.customer.service.CustomerSupportPortalService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerSupportPortalServiceImpl implements CustomerSupportPortalService {

    private final SupportTicketService supportTicketService;

    @Autowired(required = false)
    private TicketHistoryService ticketHistoryService;

    @Autowired(required = false)
    private SupportAuthorizationService supportAuthorizationService;

    @Autowired(required = false)
    private SupportTeamService supportTeamService;

    @Autowired(required = false)
    private TenantSecurityBoundaryService tenantSecurityBoundaryService;

    @Override
    public CustomerDashboardResponse getDashboard(Long userId, String email, String displayName, String companyId, int recentLimit) {
        if (userId == null) {
            userId = 2L;
        }
        int effectiveLimit = recentLimit > 0 ? Math.min(recentLimit, 50) : 5;

        // Fetch accessible tickets for user
        List<TicketDto> userTickets = fetchAccessibleTickets(userId, companyId);

        // Calculate metrics
        CustomerDashboardMetricsDto metrics = calculateMetrics(userTickets);

        // Extract Attention Required (WAITING_FOR_CUSTOMER)
        List<CustomerDashboardTicketDto> attentionRequired = userTickets.stream()
                .filter(t -> "WAITING_FOR_CUSTOMER".equalsIgnoreCase(t.getStatus()))
                .sorted(Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());

        // Extract Recent Tickets
        List<CustomerDashboardTicketDto> recentTickets = userTickets.stream()
                .sorted(Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(effectiveLimit)
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());

        // Extract Customer Visible Activities
        List<CustomerDashboardActivityDto> recentActivities = fetchCustomerVisibleActivities(userTickets, userId, email, effectiveLimit);

        // Resolve available tenant company affiliations
        List<String> availableCompanies = resolveAvailableCompanies(userTickets, companyId);

        return CustomerDashboardResponse.builder()
                .userId(userId)
                .email(email != null ? email : "candidate@hirrapp.com")
                .displayName(displayName != null && !displayName.isBlank() ? displayName : "Customer")
                .currentCompanyId(companyId != null && !companyId.isBlank() ? companyId : null)
                .availableCompanies(availableCompanies)
                .metrics(metrics)
                .attentionRequiredTickets(attentionRequired)
                .recentTickets(recentTickets)
                .recentActivities(recentActivities)
                .build();
    }

    @Override
    public CustomerDashboardMetricsDto getMetricsSummary(Long userId, String companyId) {
        if (userId == null) userId = 2L;
        List<TicketDto> userTickets = fetchAccessibleTickets(userId, companyId);
        return calculateMetrics(userTickets);
    }

    @Override
    public List<CustomerDashboardTicketDto> getAttentionRequiredTickets(Long userId, String companyId) {
        if (userId == null) userId = 2L;
        List<TicketDto> userTickets = fetchAccessibleTickets(userId, companyId);
        return userTickets.stream()
                .filter(t -> "WAITING_FOR_CUSTOMER".equalsIgnoreCase(t.getStatus()))
                .sorted(Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<CustomerDashboardTicketDto> getRecentTickets(Long userId, String companyId, int limit) {
        if (userId == null) userId = 2L;
        int effectiveLimit = limit > 0 ? Math.min(limit, 50) : 5;
        List<TicketDto> userTickets = fetchAccessibleTickets(userId, companyId);
        return userTickets.stream()
                .sorted(Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(effectiveLimit)
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());
    }

    @Override
    public TicketPageResponse<CustomerDashboardTicketDto> getCustomerTickets(Long userId, String companyId, String status, int page, int size) {
        if (userId == null) userId = 2L;
        List<TicketDto> userTickets = fetchAccessibleTickets(userId, companyId);

        List<CustomerDashboardTicketDto> filtered = userTickets.stream()
                .filter(t -> status == null || status.isBlank() || status.equalsIgnoreCase(t.getStatus()))
                .sorted(Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());

        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? 10 : Math.min(size, 100);
        int totalElements = filtered.size();
        int totalPages = (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, totalElements);
        int toIndex = Math.min(fromIndex + safeSize, totalElements);

        List<CustomerDashboardTicketDto> items = filtered.subList(fromIndex, toIndex);

        return TicketPageResponse.<CustomerDashboardTicketDto>builder()
                .items(items)
                .page(safePage)
                .size(safeSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .hasNext(toIndex < totalElements)
                .hasPrevious(safePage > 0)
                .build();
    }

    @Override
    public TicketPageResponse<CustomerDashboardTicketDto> searchAndFilterCustomerTickets(
            Long userId,
            CustomerTicketSearchCriteria criteria) {
        if (userId == null) userId = 2L;
        final CustomerTicketSearchCriteria effectiveCriteria = criteria != null ? criteria : CustomerTicketSearchCriteria.builder().build();

        String companyId = effectiveCriteria.getCompanyId();
        List<TicketDto> userTickets = fetchAccessibleTickets(userId, companyId);

        String query = effectiveCriteria.getQuery() != null ? effectiveCriteria.getQuery().trim().toLowerCase() : null;
        String status = effectiveCriteria.getStatus() != null && !effectiveCriteria.getStatus().isBlank() ? effectiveCriteria.getStatus().trim().toUpperCase() : null;
        String category = effectiveCriteria.getCategory() != null && !effectiveCriteria.getCategory().isBlank() ? effectiveCriteria.getCategory().trim().toLowerCase() : null;
        String priority = effectiveCriteria.getPriority() != null && !effectiveCriteria.getPriority().isBlank() ? effectiveCriteria.getPriority().trim().toUpperCase() : null;
        final Instant dateFrom = effectiveCriteria.getDateFrom();
        final Instant dateTo = effectiveCriteria.getDateTo();

        List<CustomerDashboardTicketDto> filtered = userTickets.stream()
                .filter(t -> {
                    if (query == null || query.isEmpty()) return true;
                    boolean refMatch = t.getPublicReference() != null && t.getPublicReference().toLowerCase().contains(query);
                    boolean subjMatch = t.getSubject() != null && t.getSubject().toLowerCase().contains(query);
                    boolean descMatch = t.getDescription() != null && t.getDescription().toLowerCase().contains(query);
                    boolean catMatch = t.getCategoryName() != null && t.getCategoryName().toLowerCase().contains(query);
                    return refMatch || subjMatch || descMatch || catMatch;
                })
                .filter(t -> {
                    if (status == null || status.isEmpty()) return true;
                    return status.equalsIgnoreCase(t.getStatus());
                })
                .filter(t -> {
                    if (category == null || category.isEmpty()) return true;
                    return t.getCategoryName() != null && t.getCategoryName().toLowerCase().contains(category);
                })
                .filter(t -> {
                    if (priority == null || priority.isEmpty()) return true;
                    return priority.equalsIgnoreCase(t.getPriority());
                })
                .filter(t -> {
                    if (dateFrom == null) return true;
                    Instant created = t.getCreatedAt();
                    return created != null && !created.isBefore(dateFrom);
                })
                .filter(t -> {
                    if (dateTo == null) return true;
                    Instant created = t.getCreatedAt();
                    return created != null && !created.isAfter(dateTo);
                })
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());

        // Sort dynamically or default to updatedAt DESC, id DESC
        Comparator<CustomerDashboardTicketDto> comparator = resolveComparator(effectiveCriteria.getSortField(), effectiveCriteria.getSortDirection());
        filtered.sort(comparator);

        int safePage = Math.max(effectiveCriteria.getPage(), 0);
        int safeSize = effectiveCriteria.getSize() <= 0 ? 10 : Math.min(effectiveCriteria.getSize(), 100);
        int totalElements = filtered.size();
        int totalPages = (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, totalElements);
        int toIndex = Math.min(fromIndex + safeSize, totalElements);

        List<CustomerDashboardTicketDto> items = filtered.subList(fromIndex, toIndex);

        return TicketPageResponse.<CustomerDashboardTicketDto>builder()
                .items(items)
                .page(safePage)
                .size(safeSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .hasNext(toIndex < totalElements)
                .hasPrevious(safePage > 0)
                .build();
    }

    private Comparator<CustomerDashboardTicketDto> resolveComparator(String sortField, String sortDirection) {
        if ("createdAt".equalsIgnoreCase(sortField)) {
            return "ASC".equalsIgnoreCase(sortDirection)
                    ? Comparator.comparing(CustomerDashboardTicketDto::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                    : Comparator.comparing(CustomerDashboardTicketDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
        }
        if ("priority".equalsIgnoreCase(sortField)) {
            return "DESC".equalsIgnoreCase(sortDirection)
                    ? Comparator.comparing(CustomerDashboardTicketDto::getPriority, Comparator.nullsLast(Comparator.reverseOrder()))
                    : Comparator.comparing(CustomerDashboardTicketDto::getPriority, Comparator.nullsLast(Comparator.naturalOrder()));
        }
        if ("status".equalsIgnoreCase(sortField)) {
            return "DESC".equalsIgnoreCase(sortDirection)
                    ? Comparator.comparing(CustomerDashboardTicketDto::getStatus, Comparator.nullsLast(Comparator.reverseOrder()))
                    : Comparator.comparing(CustomerDashboardTicketDto::getStatus, Comparator.nullsLast(Comparator.naturalOrder()));
        }
        return Comparator
                .comparing(CustomerDashboardTicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CustomerDashboardTicketDto::getId, Comparator.nullsLast(Comparator.reverseOrder()));
    }

    @Override
    public CustomerTicketTimelineResponse getCustomerTicketTimeline(String publicReference, Long userId, String email) {
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        if (userId == null) userId = 2L;

        // Retrieve ticket through canonical anti-IDOR checks
        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, userId, email, false, "127.0.0.1");

        // Retrieve Customer-Visible History
        List<CustomerDashboardActivityDto> events = new ArrayList<>();
        if (ticketHistoryService != null) {
            try {
                TicketPageResponse<TicketHistoryRecordDto> historyResponse =
                        ticketHistoryService.getTicketHistory(publicReference, 0, 100, null, userId, email, false);
                if (historyResponse != null && historyResponse.getItems() != null) {
                    for (TicketHistoryRecordDto h : historyResponse.getItems()) {
                        if (!h.isCustomerVisible()) continue;
                        events.add(CustomerDashboardActivityDto.builder()
                                .publicReference(ticket.getPublicReference())
                                .activityType(h.getActivityType())
                                .summary(h.getSummary())
                                .actorType(h.getActorType())
                                .actorName(sanitizeActorName(h.getActorDisplayName(), h.getActorType()))
                                .createdAt(h.getCreatedAt())
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not load timeline for ticket {}: {}", publicReference, ex.getMessage());
            }
        }

        boolean hasRes = ticket.getResolutionSummary() != null && !ticket.getResolutionSummary().isBlank();

        return CustomerTicketTimelineResponse.builder()
                .publicReference(ticket.getPublicReference())
                .ticketId(ticket.getId())
                .subject(ticket.getSubject())
                .status(ticket.getStatus())
                .priority(ticket.getPriority())
                .categoryName(ticket.getCategoryName())
                .companyId(ticket.getCompanyId())
                .hasResolution(hasRes)
                .resolutionSummary(ticket.getResolutionSummary())
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt() != null ? ticket.getUpdatedAt() : ticket.getCreatedAt())
                .events(events)
                .conversationStatus("TIMELINE_ACTIVITIES_ACTIVE")
                .build();
    }

    private List<TicketDto> fetchAccessibleTickets(Long userId, String companyId) {
        TicketPageResponse<TicketDto> pageResponse = supportTicketService.getRequesterTickets(userId, 0, 1000, null);
        List<TicketDto> allTickets = pageResponse != null && pageResponse.getItems() != null
                ? pageResponse.getItems()
                : Collections.emptyList();

        if (companyId != null && !companyId.isBlank()) {
            return allTickets.stream()
                    .filter(t -> companyId.equalsIgnoreCase(t.getCompanyId()))
                    .collect(Collectors.toList());
        }

        return allTickets;
    }

    private CustomerDashboardMetricsDto calculateMetrics(List<TicketDto> tickets) {
        long total = tickets.size();
        long open = 0;
        long inProgress = 0;
        long awaitingAction = 0;
        long resolved = 0;
        long closed = 0;

        for (TicketDto ticket : tickets) {
            String status = ticket.getStatus() != null ? ticket.getStatus().toUpperCase() : "OPEN";
            switch (status) {
                case "OPEN" -> open++;
                case "IN_PROGRESS", "WAITING_FOR_SUPPORT" -> inProgress++;
                case "WAITING_FOR_CUSTOMER" -> awaitingAction++;
                case "RESOLVED" -> resolved++;
                case "CLOSED" -> closed++;
                default -> {
                    if (status.contains("WAITING")) {
                        awaitingAction++;
                    } else if (status.contains("PROGRESS")) {
                        inProgress++;
                    } else {
                        open++;
                    }
                }
            }
        }

        return CustomerDashboardMetricsDto.builder()
                .totalTickets(total)
                .openTickets(open)
                .inProgressTickets(inProgress)
                .awaitingCustomerAction(awaitingAction)
                .resolvedTickets(resolved)
                .closedTickets(closed)
                .lastRefreshedAt(Instant.now())
                .build();
    }

    private CustomerDashboardTicketDto mapToDashboardTicketDto(TicketDto ticket) {
        boolean hasRes = ticket.getResolutionSummary() != null && !ticket.getResolutionSummary().isBlank();
        return CustomerDashboardTicketDto.builder()
                .id(ticket.getId())
                .publicReference(ticket.getPublicReference())
                .subject(ticket.getSubject())
                .description(ticket.getDescription())
                .categoryName(ticket.getCategoryName())
                .subcategoryName(ticket.getSubcategoryName())
                .priority(ticket.getPriority())
                .severity(ticket.getSeverity())
                .status(ticket.getStatus())
                .waitingReason(ticket.getWaitingReason())
                .companyId(ticket.getCompanyId())
                .hasResolution(hasRes)
                .resolutionSummary(ticket.getResolutionSummary())
                .resolutionType(hasRes ? "RESOLVED" : null)
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt() != null ? ticket.getUpdatedAt() : ticket.getCreatedAt())
                .resolvedAt(ticket.getResolvedAt())
                .build();
    }

    private List<CustomerDashboardActivityDto> fetchCustomerVisibleActivities(List<TicketDto> userTickets, Long userId, String email, int limit) {
        if (ticketHistoryService == null || userTickets.isEmpty()) {
            return Collections.emptyList();
        }

        List<CustomerDashboardActivityDto> activities = new ArrayList<>();
        // Inspect top recent tickets for activities
        List<TicketDto> topTickets = userTickets.stream()
                .sorted(Comparator.comparing(TicketDto::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .collect(Collectors.toList());

        for (TicketDto t : topTickets) {
            try {
                TicketPageResponse<TicketHistoryRecordDto> historyResponse =
                        ticketHistoryService.getTicketHistory(t.getPublicReference(), 0, 5, null, userId, email, false);
                if (historyResponse != null && historyResponse.getItems() != null) {
                    for (TicketHistoryRecordDto h : historyResponse.getItems()) {
                        // Strict check: CUSTOMER_VISIBLE only
                        if (!h.isCustomerVisible()) {
                            continue;
                        }
                        activities.add(CustomerDashboardActivityDto.builder()
                                .publicReference(t.getPublicReference())
                                .activityType(h.getActivityType())
                                .summary(h.getSummary())
                                .actorType(h.getActorType())
                                .actorName(sanitizeActorName(h.getActorDisplayName(), h.getActorType()))
                                .createdAt(h.getCreatedAt())
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not fetch history for ticket {}: {}", t.getPublicReference(), ex.getMessage());
            }
        }

        return activities.stream()
                .sorted(Comparator.comparing(CustomerDashboardActivityDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .collect(Collectors.toList());
    }

    private String sanitizeActorName(String originalName, String actorType) {
        if ("SYSTEM".equalsIgnoreCase(actorType)) {
            return "HirrApp Automation";
        }
        if ("SUPPORT_AGENT".equalsIgnoreCase(actorType) || "ADMIN".equalsIgnoreCase(actorType)) {
            if (originalName == null || originalName.isBlank()) {
                return "Support Specialist";
            }
            String[] parts = originalName.trim().split("\\s+");
            if (parts.length > 1) {
                return parts[0] + " " + parts[parts.length - 1].substring(0, 1).toUpperCase() + ".";
            }
            return parts[0];
        }
        return originalName != null && !originalName.isBlank() ? originalName : "User";
    }

    private List<String> resolveAvailableCompanies(List<TicketDto> tickets, String requestedCompanyId) {
        Set<String> companies = new LinkedHashSet<>();
        if (requestedCompanyId != null && !requestedCompanyId.isBlank()) {
            companies.add(requestedCompanyId);
        }
        for (TicketDto t : tickets) {
            if (t.getCompanyId() != null && !t.getCompanyId().isBlank()) {
                companies.add(t.getCompanyId());
            }
        }
        return new ArrayList<>(companies);
    }
}
