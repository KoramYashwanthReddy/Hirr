package com.hyrrapp.modules.support.customer;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.support.customer.controller.CustomerSupportPortalController;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardMetricsDto;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardResponse;
import com.hyrrapp.modules.support.customer.dto.CustomerDashboardTicketDto;
import com.hyrrapp.modules.support.customer.service.CustomerSupportPortalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.security.access.AccessDeniedException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CustomerSupportPortalControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CustomerSupportPortalService customerSupportPortalService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomerSupportPortalController customerSupportPortalController;

    @BeforeEach
    void setUp() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated("candidate@hirrapp.com", "n/a", List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        lenient().when(userRepository.findByEmail("candidate@hirrapp.com"))
                .thenReturn(Optional.of(User.builder().id(2L).email("candidate@hirrapp.com").name("Test Candidate").build()));
        mockMvc = MockMvcBuilders.standaloneSetup(customerSupportPortalController)
                .defaultRequest(get("/").principal(authentication))
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/support/customer/dashboard returns personalized customer dashboard")
    void testGetDashboard_ReturnsSuccess() throws Exception {
        CustomerDashboardResponse response = CustomerDashboardResponse.builder()
                .userId(2L)
                .email("candidate@hirrapp.com")
                .displayName("Test Candidate")
                .metrics(CustomerDashboardMetricsDto.builder()
                        .totalTickets(5)
                        .openTickets(2)
                        .inProgressTickets(1)
                        .awaitingCustomerAction(1)
                        .resolvedTickets(1)
                        .closedTickets(0)
                        .build())
                .attentionRequiredTickets(Collections.singletonList(
                        CustomerDashboardTicketDto.builder()
                                .publicReference("HIRR-TEST99")
                                .subject("Action required for verification")
                                .status("WAITING_FOR_CUSTOMER")
                                .waitingReason("Upload photo ID")
                                .build()
                ))
                .recentTickets(Collections.emptyList())
                .recentActivities(Collections.emptyList())
                .build();

        when(customerSupportPortalService.getDashboard(anyLong(), anyString(), anyString(), any(), anyInt()))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/support/customer/dashboard")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("candidate@hirrapp.com"))
                .andExpect(jsonPath("$.metrics.totalTickets").value(5))
                .andExpect(jsonPath("$.attentionRequiredTickets[0].publicReference").value("HIRR-TEST99"))
                .andExpect(jsonPath("$.attentionRequiredTickets[0].waitingReason").value("Upload photo ID"));
    }

    @Test
    @DisplayName("GET /api/v1/support/customer/dashboard/summary returns metrics summary")
    void testGetMetricsSummary() throws Exception {
        CustomerDashboardMetricsDto summary = CustomerDashboardMetricsDto.builder()
                .totalTickets(3)
                .openTickets(1)
                .awaitingCustomerAction(1)
                .resolvedTickets(1)
                .build();

        when(customerSupportPortalService.getMetricsSummary(anyLong(), any()))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/customer/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").value(3))
                .andExpect(jsonPath("$.awaitingCustomerAction").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/support/customer/dashboard/attention-required returns tickets awaiting user")
    void testGetAttentionRequired() throws Exception {
        List<CustomerDashboardTicketDto> list = Collections.singletonList(
                CustomerDashboardTicketDto.builder()
                        .publicReference("HIRR-ATTN01")
                        .status("WAITING_FOR_CUSTOMER")
                        .waitingReason("Missing resume format")
                        .build()
        );

        when(customerSupportPortalService.getAttentionRequiredTickets(anyLong(), any()))
                .thenReturn(list);

        mockMvc.perform(get("/api/v1/support/customer/dashboard/attention-required"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].publicReference").value("HIRR-ATTN01"))
                .andExpect(jsonPath("$[0].status").value("WAITING_FOR_CUSTOMER"));
    }

    @Test
    @DisplayName("Customer portal denies requests without a persisted authenticated identity")
    void deniesMissingAuthenticatedIdentity() {
        assertThrows(AccessDeniedException.class,
                () -> customerSupportPortalController.getMetricsSummary(null, null));
    }
}
