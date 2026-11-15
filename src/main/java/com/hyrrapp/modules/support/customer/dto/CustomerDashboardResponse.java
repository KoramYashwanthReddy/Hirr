package com.hyrrapp.modules.support.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerDashboardResponse {
    private Long userId;
    private String email;
    private String displayName;
    private String currentCompanyId;
    private List<String> availableCompanies;
    private CustomerDashboardMetricsDto metrics;
    private List<CustomerDashboardTicketDto> attentionRequiredTickets;
    private List<CustomerDashboardTicketDto> recentTickets;
    private List<CustomerDashboardActivityDto> recentActivities;
}

