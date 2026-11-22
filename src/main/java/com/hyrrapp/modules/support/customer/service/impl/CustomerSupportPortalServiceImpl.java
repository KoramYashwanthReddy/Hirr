package com.hyrrapp.modules.support.customer.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.customer.dto.*;
import com.hyrrapp.modules.support.customer.service.CustomerSupportPortalService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.dto.RequesterTicketMetrics;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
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
        userId = requireUserId(userId);
        int effectiveLimit = recentLimit > 0 ? Math.min(recentLimit, 50) : 5;

        CustomerDashboardMetricsDto metrics = calculateMetrics(supportTicketService.getRequesterTicketMetrics(userId, companyId));
        List<TicketDto> attentionSource = requesterPage(userId, companyId, "WAITING_FOR_CUSTOMER", null, null,
                null, null, null, "updatedAt", false, 0, 100).getItems();
        List<TicketDto> recentSource = requesterPage(userId, companyId, null, null, null,
                null, null, null, "updatedAt", false, 0, effectiveLimit).getItems();
        List<CustomerDashboardTicketDto> attentionRequired = attentionSource.stream()
                .map(this::mapToDashboardTicketDto).collect(Collectors.toList());
        List<CustomerDashboardTicketDto> recentTickets = recentSource.stream()
                .map(this::mapToDashboardTicketDto).collect(Collectors.toList());

        // Extract Customer Visible Activities
        List<CustomerDashboardActivityDto> recentActivities = fetchCustomerVisibleActivities(recentSource, userId, email, effectiveLimit);

        // Resolve available tenant company affiliations
        List<String> availableCompanies = resolveAvailableCompanies(supportTicketService.getRequesterCompanyIds(userId), companyId);

        return CustomerDashboardResponse.builder()
                .userId(userId)
                .email(email)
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
        userId = requireUserId(userId);
        return calculateMetrics(supportTicketService.getRequesterTicketMetrics(userId, companyId));
    }

    @Override
    public List<CustomerDashboardTicketDto> getAttentionRequiredTickets(Long userId, String companyId) {
        userId = requireUserId(userId);
        return requesterPage(userId, companyId, "WAITING_FOR_CUSTOMER", null, null, null, null,
                null, "updatedAt", false, 0, 100).getItems().stream()
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<CustomerDashboardTicketDto> getRecentTickets(Long userId, String companyId, int limit) {
        userId = requireUserId(userId);
        int effectiveLimit = limit > 0 ? Math.min(limit, 50) : 5;
        return requesterPage(userId, companyId, null, null, null, null, null, null,
                "updatedAt", false, 0, effectiveLimit).getItems().stream()
                .map(this::mapToDashboardTicketDto)
                .collect(Collectors.toList());
    }

    @Override
    public TicketPageResponse<CustomerDashboardTicketDto> getCustomerTickets(Long userId, String companyId, String status, int page, int size) {
        userId = requireUserId(userId);
        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? 10 : Math.min(size, 100);
        return mapPage(requesterPage(userId, companyId, status, null, null, null, null,
                null, "updatedAt", false, safePage, safeSize));
    }

    @Override
    public TicketPageResponse<CustomerDashboardTicketDto> searchAndFilterCustomerTickets(
            Long userId,
            CustomerTicketSearchCriteria criteria) {
        userId = requireUserId(userId);
        final CustomerTicketSearchCriteria effectiveCriteria = criteria != null ? criteria : CustomerTicketSearchCriteria.builder().build();

        int safePage = Math.max(effectiveCriteria.getPage(), 0);
        int safeSize = effectiveCriteria.getSize() <= 0 ? 10 : Math.min(effectiveCriteria.getSize(), 100);
        return mapPage(requesterPage(userId, effectiveCriteria.getCompanyId(), effectiveCriteria.getStatus(),
                effectiveCriteria.getCategory(), effectiveCriteria.getPriority(), effectiveCriteria.getDateFrom(),
                effectiveCriteria.getDateTo(), effectiveCriteria.getQuery(), normalizeSortField(effectiveCriteria.getSortField()),
                "ASC".equalsIgnoreCase(effectiveCriteria.getSortDirection()), safePage, safeSize));
    }

    @Override
    public CustomerTicketTimelineResponse getCustomerTicketTimeline(String publicReference, Long userId, String email) {
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        userId = requireUserId(userId);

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

    private TicketPageResponse<TicketDto> requesterPage(Long userId, String companyId, String status,
                                                         String category, String priority, Instant dateFrom,
                                                         Instant dateTo, String query, String sortField,
                                                         boolean ascending, int page, int size) {
        return supportTicketService.searchRequesterTickets(requireUserId(userId), companyId, status, category,
                priority, dateFrom, dateTo, query, sortField, ascending, page, size);
    }

    private TicketPageResponse<CustomerDashboardTicketDto> mapPage(TicketPageResponse<TicketDto> source) {
        List<CustomerDashboardTicketDto> items = source.getItems() == null ? Collections.emptyList()
                : source.getItems().stream().map(this::mapToDashboardTicketDto).toList();
        return TicketPageResponse.<CustomerDashboardTicketDto>builder()
                .items(items).page(source.getPage()).size(source.getSize())
                .totalElements(source.getTotalElements()).totalPages(source.getTotalPages())
                .hasNext(source.isHasNext()).hasPrevious(source.isHasPrevious()).build();
    }

    private String normalizeSortField(String field) {
        if (field == null) return "updatedAt";
        for (String supported : List.of("createdAt", "updatedAt", "priority", "status")) {
            if (supported.equalsIgnoreCase(field)) return supported;
        }
        return "updatedAt";
    }

    private Long requireUserId(Long userId) {
        if (userId == null) {
            throw new AccessDeniedException("A persisted authenticated user is required for customer support access");
        }
        return userId;
    }

    private CustomerDashboardMetricsDto calculateMetrics(RequesterTicketMetrics metrics) {
        return CustomerDashboardMetricsDto.builder()
                .totalTickets(metrics.totalTickets())
                .openTickets(metrics.openTickets())
                .inProgressTickets(metrics.inProgressTickets())
                .awaitingCustomerAction(metrics.awaitingCustomerAction())
                .resolvedTickets(metrics.resolvedTickets())
                .closedTickets(metrics.closedTickets())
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

    private List<String> resolveAvailableCompanies(List<String> ticketCompanies, String requestedCompanyId) {
        Set<String> companies = new LinkedHashSet<>();
        if (requestedCompanyId != null && !requestedCompanyId.isBlank()) {
            companies.add(requestedCompanyId);
        }
        if (ticketCompanies != null) {
            for (String ticketCompany : ticketCompanies) {
                if (ticketCompany != null && !ticketCompany.isBlank()) companies.add(ticketCompany);
            }
        }
        return new ArrayList<>(companies);
    }
}
