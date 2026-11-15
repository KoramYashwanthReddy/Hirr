package com.hyrrapp.modules.support.notes;

import com.hyrrapp.modules.support.customer.dto.CustomerDashboardActivityDto;
import com.hyrrapp.modules.support.customer.dto.CustomerTicketTimelineResponse;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.service.impl.SupportInternalNoteServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.impl.TicketHistoryServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Customer Internal Notes Strict Isolation & Data Leakage Prevention Tests")
class CustomerInternalNotesIsolationTest {

    @Test
    @DisplayName("TicketDto must NOT expose any internal notes field or private discussion content")
    void testTicketDtoDoesNotContainInternalNotesField() {
        TicketDto ticket = TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TEST-001")
                .subject("Payment Failure")
                .status("OPEN")
                .build();

        // Reflection check: ensure TicketDto class has no getInternalNotes or internalNotes fields
        boolean hasInternalNotesField = false;
        for (java.lang.reflect.Field field : TicketDto.class.getDeclaredFields()) {
            if (field.getName().toLowerCase().contains("internalnote") ||
                field.getName().toLowerCase().contains("privatediscussion")) {
                hasInternalNotesField = true;
                break;
            }
        }
        assertFalse(hasInternalNotesField, "TicketDto must not contain internal note fields");
    }

    @Test
    @DisplayName("Customer ticket timeline MUST strictly exclude INTERNAL_ONLY activities")
    void testCustomerTimelineFiltersInternalNotes() {
        List<TicketHistoryRecordDto> historyRecords = new ArrayList<>();

        // Public event
        historyRecords.add(TicketHistoryRecordDto.builder()
                .historyId("HIST-001")
                .activityType("TICKET_CREATED")
                .summary("Ticket created by customer")
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.now().minusSeconds(3600))
                .build());

        // Private internal note activity
        historyRecords.add(TicketHistoryRecordDto.builder()
                .historyId("HIST-002")
                .activityType("INTERNAL_NOTE_ADDED")
                .summary("Internal staff note added by Sarah Agent")
                .description("Private sensitive customer credit check details")
                .visibility("INTERNAL_ONLY")
                .createdAt(Instant.now().minusSeconds(1800))
                .build());

        // Another public event
        historyRecords.add(TicketHistoryRecordDto.builder()
                .historyId("HIST-003")
                .activityType("STATUS_CHANGED")
                .summary("Status changed to IN_PROGRESS")
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.now().minusSeconds(900))
                .build());

        // Simulate customer timeline filtering: filter out non-customer-visible
        List<CustomerDashboardActivityDto> customerItems = historyRecords.stream()
                .filter(TicketHistoryRecordDto::isCustomerVisible)
                .map(r -> CustomerDashboardActivityDto.builder()
                        .publicReference(r.getPublicReference())
                        .activityType(r.getActivityType())
                        .summary(r.getSummary())
                        .actorType(r.getActorType())
                        .actorName(r.getActorDisplayName())
                        .createdAt(r.getCreatedAt())
                        .build())
                .toList();

        assertEquals(2, customerItems.size(), "Only 2 public events should be visible to customer");
        assertTrue(customerItems.stream().noneMatch(i -> "INTERNAL_NOTE_ADDED".equals(i.getActivityType())));
        assertTrue(customerItems.stream().noneMatch(i -> i.getSummary().contains("Internal staff note")));
    }

    @Test
    @DisplayName("Non-support customer attempting to retrieve internal notes throws AccessDeniedException")
    void testCustomerCannotAccessInternalNotes() {
        SupportInternalNoteServiceImpl service = new SupportInternalNoteServiceImpl(null, null, null);

        assertThrows(AccessDeniedException.class, () ->
                service.getInternalNotes(
                        "HIRR-TEST-001",
                        2L,
                        "customer@hyrrapp.com",
                        false, // isSupportStaff = false (Customer!)
                        "COMP-ACME-CORP"));
    }
}
