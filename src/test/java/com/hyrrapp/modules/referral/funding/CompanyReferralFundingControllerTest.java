package com.hyrrapp.modules.referral.funding;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.funding.controller.CompanyReferralFundingController;
import com.hyrrapp.modules.referral.funding.dto.*;
import com.hyrrapp.modules.referral.funding.enums.FundingAccountStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingMethod;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 37: Company Referral Funding REST Controller Tests")
class CompanyReferralFundingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CompanyReferralFundingService fundingService;

    @InjectMocks
    private CompanyReferralFundingController controller;

    private ObjectMapper objectMapper;
    private final Long companyId = 42L;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/referral-funding/account returns account details")
    void testGetFundingAccount() throws Exception {
        CompanyReferralFundingAccountDto account = CompanyReferralFundingAccountDto.builder()
                .id(1L)
                .companyId(companyId)
                .currency("USD")
                .totalFundedBalance(new BigDecimal("10000.00"))
                .reservedBalance(new BigDecimal("2000.00"))
                .restrictedBalance(BigDecimal.ZERO)
                .availableBalance(new BigDecimal("8000.00"))
                .status(FundingAccountStatus.ACTIVE)
                .build();

        when(fundingService.getOrCreateFundingAccount(eq(companyId), eq("USD"), any())).thenReturn(account);

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-funding/account", companyId)
                        .param("currency", "USD")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyId").value(companyId))
                .andExpect(jsonPath("$.data.currency").value("USD"))
                .andExpect(jsonPath("$.data.totalFundedBalance").value(10000.00))
                .andExpect(jsonPath("$.data.availableBalance").value(8000.00))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/referral-funding/balance returns balance breakdown")
    void testGetFundingBalance() throws Exception {
        CompanyReferralBalanceDto balance = CompanyReferralBalanceDto.builder()
                .companyId(companyId)
                .fundingAccountId(1L)
                .currency("USD")
                .totalFundedBalance(new BigDecimal("5000.00"))
                .reservedBalance(new BigDecimal("1000.00"))
                .restrictedBalance(BigDecimal.ZERO)
                .availableBalance(new BigDecimal("4000.00"))
                .accountStatus("ACTIVE")
                .build();

        when(fundingService.getFundingBalance(eq(companyId), eq("USD"), any())).thenReturn(balance);

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-funding/balance", companyId)
                        .param("currency", "USD")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyId").value(companyId))
                .andExpect(jsonPath("$.data.availableBalance").value(4000.00))
                .andExpect(jsonPath("$.data.reservedBalance").value(1000.00));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/referral-funding/transactions initiates deposit")
    void testInitiateFunding() throws Exception {
        InitiateFundingRequest req = InitiateFundingRequest.builder()
                .amount(new BigDecimal("2500.00"))
                .currency("USD")
                .fundingMethod(FundingMethod.ACH_TRANSFER)
                .idempotencyKey("idemp-mock-123")
                .notes("Bounty replenishment")
                .build();

        CompanyReferralFundingTransactionDto tx = CompanyReferralFundingTransactionDto.builder()
                .id(10L)
                .companyId(companyId)
                .fundingAccountId(1L)
                .transactionReference("TXN-REF-1001")
                .amount(new BigDecimal("2500.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .fundingMethod(FundingMethod.ACH_TRANSFER)
                .status(FundingTransactionStatus.INITIATED)
                .idempotencyKey("idemp-mock-123")
                .createdAt(LocalDateTime.now())
                .build();

        when(fundingService.initiateFundingTransaction(eq(companyId), any(InitiateFundingRequest.class), any()))
                .thenReturn(tx);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-funding/transactions", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionReference").value("TXN-REF-1001"))
                .andExpect(jsonPath("$.data.amount").value(2500.00))
                .andExpect(jsonPath("$.data.status").value("INITIATED"));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/referral-funding/transactions/{ref}/confirm succeeds")
    void testConfirmFunding() throws Exception {
        ConfirmFundingRequest req = ConfirmFundingRequest.builder()
                .gatewayPaymentId("gw-stripe-999")
                .verificationNotes("Webhook confirmed payment")
                .build();

        CompanyReferralFundingTransactionDto tx = CompanyReferralFundingTransactionDto.builder()
                .id(10L)
                .companyId(companyId)
                .transactionReference("TXN-REF-1001")
                .amount(new BigDecimal("2500.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.SUCCEEDED)
                .gatewayPaymentId("gw-stripe-999")
                .build();

        when(fundingService.confirmFundingTransaction(eq(companyId), eq("TXN-REF-1001"), any(ConfirmFundingRequest.class), any()))
                .thenReturn(tx);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-funding/transactions/{ref}/confirm", companyId, "TXN-REF-1001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.data.gatewayPaymentId").value("gw-stripe-999"));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/referral-funding/transactions/{ref}/cancel cancels pending deposit")
    void testCancelFunding() throws Exception {
        CompanyReferralFundingTransactionDto tx = CompanyReferralFundingTransactionDto.builder()
                .id(10L)
                .companyId(companyId)
                .transactionReference("TXN-REF-1001")
                .amount(new BigDecimal("2500.00"))
                .currency("USD")
                .status(FundingTransactionStatus.CANCELLED)
                .build();

        when(fundingService.cancelFundingTransaction(eq(companyId), eq("TXN-REF-1001"), any(), any())).thenReturn(tx);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-funding/transactions/{ref}/cancel", companyId, "TXN-REF-1001")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/referral-funding/transactions returns paginated list")
    void testGetTransactions() throws Exception {
        CompanyReferralFundingTransactionDto tx = CompanyReferralFundingTransactionDto.builder()
                .id(10L)
                .companyId(companyId)
                .transactionReference("TXN-REF-1001")
                .amount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(FundingTransactionStatus.SUCCEEDED)
                .build();

        Page<CompanyReferralFundingTransactionDto> page = new PageImpl<>(List.of(tx), PageRequest.of(0, 10), 1);
        when(fundingService.getTransactionHistory(eq(companyId), any(), any(), any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-funding/transactions", companyId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].transactionReference").value("TXN-REF-1001"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }
}
