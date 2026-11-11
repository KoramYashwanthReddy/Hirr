package com.hyrrapp.modules.referral.escrow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.referral.escrow.controller.ReferralRewardEscrowController;
import com.hyrrapp.modules.referral.escrow.dto.AllocateRewardEscrowRequest;
import com.hyrrapp.modules.referral.escrow.dto.ReferralPendingPayableDto;
import com.hyrrapp.modules.referral.escrow.dto.ReferralRewardEscrowAllocationDto;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.service.ReferralRewardEscrowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralRewardEscrowControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralRewardEscrowService escrowService;

    @InjectMocks
    private ReferralRewardEscrowController controller;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new org.springframework.data.web.PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("1. POST /api/v1/companies/{companyId}/referral/escrow/allocate successfully allocates escrow")
    void testAllocateRewardEscrowEndpoint() throws Exception {
        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(500L)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .idempotencyKey("IDEM-CTRL-1")
                .build();

        ReferralRewardEscrowAllocationDto responseDto = ReferralRewardEscrowAllocationDto.builder()
                .id(101L)
                .allocationReference("ESC-ALLOC-XYZ")
                .companyId(1L)
                .campaignId(100L)
                .referralSubmissionId(500L)
                .beneficiaryUserId(42L)
                .grossAmount(new BigDecimal("1000.00"))
                .netPayableAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(EscrowAllocationStatus.ALLOCATED)
                .build();

        when(escrowService.allocateRewardEscrow(eq(1L), any(), any())).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/companies/1/referral/escrow/allocate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.allocationReference").value("ESC-ALLOC-XYZ"))
                .andExpect(jsonPath("$.data.grossAmount").value(1000.00));
    }

    @Test
    @DisplayName("2. GET /api/v1/companies/{companyId}/referral/escrow/allocations/{id} retrieves allocation")
    void testGetEscrowAllocationByIdEndpoint() throws Exception {
        ReferralRewardEscrowAllocationDto responseDto = ReferralRewardEscrowAllocationDto.builder()
                .id(101L)
                .allocationReference("ESC-ALLOC-XYZ")
                .companyId(1L)
                .grossAmount(new BigDecimal("1000.00"))
                .status(EscrowAllocationStatus.ALLOCATED)
                .build();

        when(escrowService.getEscrowAllocationById(eq(1L), eq(101L), any())).thenReturn(responseDto);

        mockMvc.perform(get("/api/v1/companies/1/referral/escrow/allocations/101")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.allocationReference").value("ESC-ALLOC-XYZ"));
    }

    @Test
    @DisplayName("3. GET /api/v1/companies/{companyId}/referral/escrow/payables/{id} retrieves pending payable")
    void testGetPendingPayableByIdEndpoint() throws Exception {
        ReferralPendingPayableDto responseDto = ReferralPendingPayableDto.builder()
                .id(201L)
                .payableReference("PAY-REF-ABC")
                .companyId(1L)
                .netPayableAmount(new BigDecimal("1000.00"))
                .status(PendingPayableStatus.PENDING_MATURATION)
                .build();

        when(escrowService.getPendingPayableById(eq(1L), eq(201L), any())).thenReturn(responseDto);

        mockMvc.perform(get("/api/v1/companies/1/referral/escrow/payables/201")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(201))
                .andExpect(jsonPath("$.data.payableReference").value("PAY-REF-ABC"));
    }

    @Test
    @DisplayName("4. GET /api/v1/companies/{companyId}/referral/escrow/allocations searches allocations")
    void testSearchAllocationsEndpoint() throws Exception {
        ReferralRewardEscrowAllocationDto responseDto = ReferralRewardEscrowAllocationDto.builder()
                .id(101L)
                .allocationReference("ESC-ALLOC-XYZ")
                .companyId(1L)
                .grossAmount(new BigDecimal("1000.00"))
                .status(EscrowAllocationStatus.ALLOCATED)
                .build();

        when(escrowService.searchEscrowAllocations(eq(1L), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(responseDto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/companies/1/referral/escrow/allocations")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(101));
    }
}

