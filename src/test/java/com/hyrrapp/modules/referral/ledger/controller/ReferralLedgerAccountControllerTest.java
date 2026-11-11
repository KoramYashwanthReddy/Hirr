package com.hyrrapp.modules.referral.ledger.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import com.hyrrapp.modules.referral.ledger.enums.MappingStatus;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerAccountService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralLedgerAccountControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralLedgerAccountService accountService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralLedgerAccountController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/ledger/accounts: List accounts")
    void testListAccounts() throws Exception {
        LedgerAccountDto dto = LedgerAccountDto.builder()
                .id(1L)
                .accountCode("1010-CASH")
                .accountName("Cash Clearing")
                .accountType(AccountType.ASSET)
                .status(AccountStatus.ACTIVE)
                .build();

        when(accountService.listAccounts(100L)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/companies/100/ledger/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].accountCode").value("1010-CASH"));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/ledger/accounts/tree: Retrieve account tree")
    void testGetAccountTree() throws Exception {
        LedgerAccountTreeNodeDto node = LedgerAccountTreeNodeDto.builder()
                .id(1L)
                .accountCode("1000-ASSETS")
                .accountName("Assets")
                .accountType(AccountType.ASSET)
                .children(List.of(
                        LedgerAccountTreeNodeDto.builder().id(2L).accountCode("1010-CASH").accountName("Cash").build()
                ))
                .build();

        when(accountService.getAccountTree(100L)).thenReturn(List.of(node));

        mockMvc.perform(get("/api/v1/companies/100/ledger/accounts/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].accountCode").value("1000-ASSETS"))
                .andExpect(jsonPath("$.data[0].children[0].accountCode").value("1010-CASH"));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/ledger/accounts: Create account")
    void testCreateAccount() throws Exception {
        CreateLedgerAccountRequest req = CreateLedgerAccountRequest.builder()
                .accountCode("2010-FUNDS")
                .accountName("Company Funds")
                .accountType(AccountType.LIABILITY)
                .currency("USD")
                .build();

        LedgerAccountDto dto = LedgerAccountDto.builder()
                .id(10L)
                .accountCode("2010-FUNDS")
                .accountName("Company Funds")
                .accountType(AccountType.LIABILITY)
                .build();

        when(accountService.createAccount(eq(100L), any(CreateLedgerAccountRequest.class), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/100/ledger/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accountCode").value("2010-FUNDS"));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/ledger/mappings: Create account mapping")
    void testCreateMapping() throws Exception {
        CreateAccountMappingRequest req = CreateAccountMappingRequest.builder()
                .classificationCode("COMPANY_FUNDING_DEPOSIT")
                .debitAccountCode("1010-CASH")
                .creditAccountCode("2010-FUNDS")
                .currency("USD")
                .build();

        AccountMappingDto dto = AccountMappingDto.builder()
                .id(50L)
                .classificationCode("COMPANY_FUNDING_DEPOSIT")
                .debitAccountCode("1010-CASH")
                .creditAccountCode("2010-FUNDS")
                .versionNumber(1)
                .status(MappingStatus.ACTIVE)
                .build();

        when(accountService.createAccountMapping(eq(100L), any(CreateAccountMappingRequest.class), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/100/ledger/mappings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.classificationCode").value("COMPANY_FUNDING_DEPOSIT"))
                .andExpect(jsonPath("$.data.versionNumber").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/ledger/mappings/resolve: Resolve mapping")
    void testResolveMapping() throws Exception {
        ResolvedAccountMappingDto resolved = ResolvedAccountMappingDto.builder()
                .classificationCode("COMPANY_FUNDING_DEPOSIT")
                .classificationName("Company Funding Deposit")
                .sourceModule("REFERRAL_FUNDING")
                .debitAccountCode("1010-CASH")
                .debitAccountName("Cash Clearing")
                .creditAccountCode("2010-FUNDS")
                .creditAccountName("Company Funds")
                .currency("USD")
                .mappingVersion(1)
                .build();

        when(accountService.resolveMapping(100L, "COMPANY_FUNDING_DEPOSIT", "USD")).thenReturn(resolved);

        mockMvc.perform(get("/api/v1/companies/100/ledger/mappings/resolve")
                        .param("classificationCode", "COMPANY_FUNDING_DEPOSIT")
                        .param("currency", "USD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.classificationCode").value("COMPANY_FUNDING_DEPOSIT"))
                .andExpect(jsonPath("$.data.debitAccountCode").value("1010-CASH"));
    }
}

