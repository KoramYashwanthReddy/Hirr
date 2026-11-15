package com.hyrrapp.modules.support.customer.service;

import com.hyrrapp.modules.support.customer.dto.CustomerDashboardMetricsDto;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardResponse;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardTicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;

import java.util.List;

public interface CustomerSupportPortalService {

    CustomerDashboardResponse getDashboard(Long userId, String email, String displayName, String companyId, int recentLimit);

    CustomerDashboardMetricsDto getMetricsSummary(Long userId, String companyId);

    List<CustomerDashboardTicketDto> getAttentionRequiredTickets(Long userId, String companyId);

    List<CustomerDashboardTicketDto> getRecentTickets(Long userId, String companyId, int limit);

    TicketPageResponse<CustomerDashboardTicketDto> getCustomerTickets(Long userId, String companyId, String status, int page, int size);

    TicketPageResponse<CustomerDashboardTicketDto> searchAndFilterCustomerTickets(
            Long userId,
            com.hyrrapp.modules.support.customer.dto.CustomerTicketSearchCriteria criteria);

    com.hyrrapp.modules.support.customer.dto.CustomerTicketTimelineResponse getCustomerTicketTimeline(
            String publicReference,
            Long userId,
            String email);
}

