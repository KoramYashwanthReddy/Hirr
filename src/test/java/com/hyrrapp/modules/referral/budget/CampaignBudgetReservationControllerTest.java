package com.hyrrapp.modules.referral.budget;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.budget.controller.CampaignBudgetReservationController;
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 38: Campaign Budget & Bounty Reservation REST Controller Tests")
class CampaignBudgetReservationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CampaignBudgetReservationService budgetService;

    @InjectMocks
    private CampaignBudgetReservationController controller;

    private ObjectMapper objectMapper;
    private final Long companyId = 100L;
    private final Long campaignId = 200L;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /budget: Returns campaign referral budget balances and status")
    void testGetCampaignBudget() throws Exception {
        CampaignBudgetDto budgetDto = CampaignBudgetDto.builder()
                .id(1L)
                .budgetCode("CRB-2026-001")
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(new BigDecimal("2500.00"))
                .consumedAmount(new BigDecimal("1000.00"))
                .availableBudget(new BigDecimal("6500.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build();

        when(budgetService.getOrCreateCampaignBudget(eq(companyId), eq(campaignId), any(), any())).thenReturn(budgetDto);

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/budget", companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.budgetCode").value("CRB-2026-001"))
                .andExpect(jsonPath("$.data.allocatedBudget").value(10000.00))
                .andExpect(jsonPath("$.data.availableBudget").value(6500.00))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /budget/allocations: Allocates budget to campaign from company funding")
    void testAllocateBudget() throws Exception {
        AllocateCampaignBudgetRequest request = AllocateCampaignBudgetRequest.builder()
                .amount(new BigDecimal("5000.00"))
                .currency("USD")
                .notes("Hiring expansion")
                .idempotencyKey("alloc-controller-key")
                .build();

        CampaignBudgetAllocationDto dto = CampaignBudgetAllocationDto.builder()
                .id(1L)
                .allocationReference("ALC-2026-001")
                .companyId(companyId)
                .campaignId(campaignId)
                .amount(new BigDecimal("5000.00"))
                .currency("USD")
                .allocationType(BudgetAllocationType.INITIAL_ALLOCATION)
                .createdAt(LocalDateTime.now())
                .build();

        when(budgetService.allocateBudget(eq(companyId), eq(campaignId), any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/budget/allocations", companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.allocationReference").value("ALC-2026-001"))
                .andExpect(jsonPath("$.data.amount").value(5000.00));
    }

    @Test
    @DisplayName("POST /reservations: Creates a bounty reservation against campaign budget")
    void testCreateReservation() throws Exception {
        CreateBountyReservationRequest request = CreateBountyReservationRequest.builder()
                .referralId(50L)
                .applicationId(60L)
                .rewardObligationReference("OBL-TEST-001")
                .amount(new BigDecimal("1200.00"))
                .currency("USD")
                .idempotencyKey("res-controller-key")
                .build();

        CampaignBountyReservationDto dto = CampaignBountyReservationDto.builder()
                .id(1L)
                .reservationReference("RES-2026-001")
                .companyId(companyId)
                .campaignId(campaignId)
                .rewardObligationReference("OBL-TEST-001")
                .reservedAmount(new BigDecimal("1200.00"))
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .createdAt(LocalDateTime.now())
                .build();

        when(budgetService.reserveBounty(eq(companyId), eq(campaignId), any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/reservations", companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reservationReference").value("RES-2026-001"))
                .andExpect(jsonPath("$.data.status").value("RESERVED"));
    }

    @Test
    @DisplayName("POST /reservations/{ref}/release: Releases bounty reservation back to campaign budget")
    void testReleaseReservation() throws Exception {
        ReleaseBountyReservationRequest request = ReleaseBountyReservationRequest.builder()
                .releaseReason("Candidate did not clear technical round")
                .build();

        CampaignBountyReservationDto dto = CampaignBountyReservationDto.builder()
                .reservationReference("RES-2026-001")
                .companyId(companyId)
                .campaignId(campaignId)
                .reservedAmount(new BigDecimal("1200.00"))
                .currency("USD")
                .status(BountyReservationStatus.RELEASED)
                .releaseReason("Candidate did not clear technical round")
                .build();

        when(budgetService.releaseBountyReservation(eq(companyId), eq(campaignId), eq("RES-2026-001"), any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/reservations/{ref}/release",
                        companyId, campaignId, "RES-2026-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RELEASED"));
    }

    @Test
    @DisplayName("POST /reservations/{ref}/consume: Consumes bounty reservation upon hire/joining confirmation")
    void testConsumeReservation() throws Exception {
        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .payoutReference("PAY-2026-999")
                .notes("Joining milestone verified")
                .build();

        CampaignBountyReservationDto dto = CampaignBountyReservationDto.builder()
                .reservationReference("RES-2026-001")
                .companyId(companyId)
                .campaignId(campaignId)
                .reservedAmount(new BigDecimal("1200.00"))
                .currency("USD")
                .status(BountyReservationStatus.CONSUMED)
                .build();

        when(budgetService.consumeBountyReservation(eq(companyId), eq(campaignId), eq("RES-2026-001"), any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/reservations/{ref}/consume",
                        companyId, campaignId, "RES-2026-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CONSUMED"));
    }
}
