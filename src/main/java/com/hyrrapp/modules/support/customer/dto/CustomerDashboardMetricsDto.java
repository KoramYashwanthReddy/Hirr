package com.hyrrapp.modules.support.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerDashboardMetricsDto {
    private long totalTickets;
    private long openTickets;
    private long inProgressTickets;
    private long awaitingCustomerAction;
    private long resolvedTickets;
    private long closedTickets;
    private Instant lastRefreshedAt;
}

