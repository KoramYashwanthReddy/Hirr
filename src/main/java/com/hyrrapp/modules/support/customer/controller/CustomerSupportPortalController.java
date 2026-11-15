package com.hyrrapp.modules.support.customer.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardMetricsDto;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardResponse;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardTicketDto;
import com.hyrrapp.modules.support.customer.service.CustomerSupportPortalService;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/customer")
@RequiredArgsConstructor
public class CustomerSupportPortalController {

    private final CustomerSupportPortalService customerSupportPortalService;
    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CustomerDashboardResponse> getDashboard(
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "10") int recentLimit,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String displayName = user != null && user.getName() != null ? user.getName() : email.split("@")[0];

        CustomerDashboardResponse dashboard = customerSupportPortalService.getDashboard(userId, email, displayName, companyId, recentLimit);
        return ResponseEntity.ok(dashboard);
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CustomerDashboardMetricsDto> getMetricsSummary(
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;

        CustomerDashboardMetricsDto summary = customerSupportPortalService.getMetricsSummary(userId, companyId);
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/dashboard/attention-required")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<CustomerDashboardTicketDto>> getAttentionRequiredTickets(
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;

        List<CustomerDashboardTicketDto> attention = customerSupportPortalService.getAttentionRequiredTickets(userId, companyId);
        return ResponseEntity.ok(attention);
    }

    @GetMapping("/dashboard/recent-tickets")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<CustomerDashboardTicketDto>> getRecentTickets(
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "5") int limit,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;

        List<CustomerDashboardTicketDto> recent = customerSupportPortalService.getRecentTickets(userId, companyId, limit);
        return ResponseEntity.ok(recent);
    }

    @GetMapping("/tickets")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketPageResponse<CustomerDashboardTicketDto>> getCustomerTickets(
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;

        TicketPageResponse<CustomerDashboardTicketDto> tickets = customerSupportPortalService.getCustomerTickets(userId, companyId, status, page, size);
        return ResponseEntity.ok(tickets);
    }

    @GetMapping("/tickets/search")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketPageResponse<CustomerDashboardTicketDto>> searchAndFilterCustomerTickets(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) java.time.Instant dateFrom,
            @RequestParam(required = false) java.time.Instant dateTo,
            @RequestParam(required = false, defaultValue = "updatedAt") String sortField,
            @RequestParam(required = false, defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;

        com.hyrrapp.modules.support.customer.dto.CustomerTicketSearchCriteria criteria =
                com.hyrrapp.modules.support.customer.dto.CustomerTicketSearchCriteria.builder()
                        .query(query)
                        .status(status)
                        .category(category)
                        .priority(priority)
                        .companyId(companyId)
                        .dateFrom(dateFrom)
                        .dateTo(dateTo)
                        .sortField(sortField)
                        .sortDirection(sortDirection)
                        .page(page)
                        .size(size)
                        .build();

        TicketPageResponse<CustomerDashboardTicketDto> results =
                customerSupportPortalService.searchAndFilterCustomerTickets(userId, criteria);
        return ResponseEntity.ok(results);
    }

    @GetMapping("/tickets/{reference}/timeline")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<com.hyrrapp.modules.support.customer.dto.CustomerTicketTimelineResponse> getTicketTimeline(
            @PathVariable String reference,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;

        com.hyrrapp.modules.support.customer.dto.CustomerTicketTimelineResponse timeline =
                customerSupportPortalService.getCustomerTicketTimeline(reference, userId, email);
        return ResponseEntity.ok(timeline);
    }

    private String resolveEmail(Authentication authentication) {
        if (authentication == null) return "candidate@hirrapp.com";
        return authentication.getName();
    }

    private User resolveUser(String email) {
        if (email == null || userRepository == null) return null;
        try {
            return userRepository.findByEmail(email).orElse(null);
        } catch (Exception ex) {
            log.debug("Error looking up user by email {}: {}", email, ex.getMessage());
            return null;
        }
    }
}

