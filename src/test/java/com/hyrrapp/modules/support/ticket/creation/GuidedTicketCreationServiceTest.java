package com.hyrrapp.modules.support.ticket.creation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.ticket.classification.dto.CategoryDto;
import com.hyrrapp.modules.support.ticket.classification.dto.SubcategoryDto;
import com.hyrrapp.modules.support.ticket.classification.service.TicketClassificationService;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketFormConfigDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionRequest;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionResponse;
import com.hyrrapp.modules.support.ticket.creation.service.GuidedTicketCreationService;
import com.hyrrapp.modules.support.ticket.creation.service.impl.GuidedTicketCreationServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GuidedTicketCreationServiceTest {

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private TicketClassificationService ticketClassificationService;

    @InjectMocks
    private GuidedTicketCreationServiceImpl guidedTicketCreationService;

    private TicketDto createdTicket;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(guidedTicketCreationService, "ticketClassificationService", ticketClassificationService);

        createdTicket = TicketDto.builder()
                .id(201L)
                .publicReference("HIRR-TEST99")
                .subject("Need assistance with application tracker")
                .description("Detailed description of the issue encountered.")
                .status("OPEN")
                .priority("NORMAL")
                .severity("SEV_3")
                .categoryName("Applications")
                .subcategoryName("Interview Scheduling")
                .createdAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("getGuidedFormConfiguration loads active categories, subcategories, and tenant scopes")
    void testGetGuidedFormConfiguration_Success() {
        CategoryDto cat = CategoryDto.builder().id(10L).name("Applications").code("CAT-APP").isActive(true).build();
        SubcategoryDto sub = SubcategoryDto.builder().id(20L).categoryId(10L).name("Interviews").code("SUB-INT").isActive(true).build();

        when(ticketClassificationService.getCategories(eq(true), isNull()))
                .thenReturn(Collections.singletonList(cat));
        when(ticketClassificationService.getSubcategoriesByCategory(eq(10L), eq(true)))
                .thenReturn(Collections.singletonList(sub));

        GuidedTicketFormConfigDto config = guidedTicketCreationService.getGuidedFormConfiguration(
                2L, "candidate@hirrapp.com", "John Doe", false);

        assertThat(config).isNotNull();
        assertThat(config.getRequesterEmail()).isEqualTo("candidate@hirrapp.com");
        assertThat(config.getCategories()).hasSize(1);
        assertThat(config.getSubcategoriesByCategory().get(10L)).hasSize(1);
        assertThat(config.isSupportAgent()).isFalse();
    }

    @Test
    @DisplayName("submitGuidedTicket creates ticket via canonical SupportTicketService")
    void testSubmitGuidedTicket_Success() {
        GuidedTicketSubmissionRequest request = GuidedTicketSubmissionRequest.builder()
                .subject("Need assistance with application tracker")
                .description("Detailed description of the issue encountered.")
                .categoryId(10L)
                .subcategoryId(20L)
                .customerReportedUrgency("MEDIUM")
                .customerReportedImpact("INDIVIDUAL_USER")
                .build();

        when(supportTicketService.createTicket(any(CreateTicketRequest.class), eq(2L), eq("candidate@hirrapp.com"), eq("John Doe"), anyString()))
                .thenReturn(createdTicket);

        GuidedTicketSubmissionResponse response = guidedTicketCreationService.submitGuidedTicket(
                request, 2L, "candidate@hirrapp.com", "John Doe", false, "127.0.0.1", null);

        assertThat(response).isNotNull();
        assertThat(response.getPublicReference()).isEqualTo("HIRR-TEST99");
        assertThat(response.getStatus()).isEqualTo("OPEN");
        assertThat(response.isIdempotentReplay()).isFalse();

        verify(supportTicketService, times(1)).createTicket(any(), eq(2L), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Customer cannot submit authoritative severity; must throw BadRequestException")
    void testSubmitGuidedTicket_CustomerAuthoritativeSeverityRejected() {
        GuidedTicketSubmissionRequest request = GuidedTicketSubmissionRequest.builder()
                .subject("Defect reported")
                .description("Detailed description of the defect.")
                .severity("SEV_1") // Customer attempted authoritative severity
                .build();

        assertThatThrownBy(() -> guidedTicketCreationService.submitGuidedTicket(
                request, 2L, "candidate@hirrapp.com", "John Doe", false, "127.0.0.1", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Customers are not authorized to set authoritative defect severity");

        verify(supportTicketService, never()).createTicket(any(), anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Idempotency guard prevents duplicate ticket creation on repeated requests")
    void testSubmitGuidedTicket_IdempotencyReplay() {
        GuidedTicketSubmissionRequest request = GuidedTicketSubmissionRequest.builder()
                .subject("Need assistance with application tracker")
                .description("Detailed description of the issue encountered.")
                .idempotencyKey("IDEM-REQ-999")
                .build();

        when(supportTicketService.createTicket(any(CreateTicketRequest.class), eq(2L), eq("candidate@hirrapp.com"), eq("John Doe"), anyString()))
                .thenReturn(createdTicket);

        // 1st invocation creates ticket
        GuidedTicketSubmissionResponse firstResponse = guidedTicketCreationService.submitGuidedTicket(
                request, 2L, "candidate@hirrapp.com", "John Doe", false, "127.0.0.1", "IDEM-REQ-999");
        assertThat(firstResponse.isIdempotentReplay()).isFalse();

        // 2nd invocation with same key reuses cached ticket
        GuidedTicketSubmissionResponse secondResponse = guidedTicketCreationService.submitGuidedTicket(
                request, 2L, "candidate@hirrapp.com", "John Doe", false, "127.0.0.1", "IDEM-REQ-999");
        assertThat(secondResponse.isIdempotentReplay()).isTrue();
        assertThat(secondResponse.getPublicReference()).isEqualTo(firstResponse.getPublicReference());

        // Canonical createTicket must have been called only once
        verify(supportTicketService, times(1)).createTicket(any(), anyLong(), anyString(), anyString(), anyString());
    }
}

