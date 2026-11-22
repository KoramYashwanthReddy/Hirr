package com.hyrrapp.modules.support.ticket.dto;

/** Aggregate requester ticket counts computed by the owning ticket store. */
public record RequesterTicketMetrics(
        long totalTickets,
        long openTickets,
        long inProgressTickets,
        long awaitingCustomerAction,
        long resolvedTickets,
        long closedTickets) {
}
