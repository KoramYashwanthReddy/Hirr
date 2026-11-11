package com.hyrrapp.modules.referral.ledger.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralLedgerControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralLedgerService ledgerService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralLedgerController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/ledger/journals: Post journal")
    void testPostJournal() throws Exception {
        PostJournalRequest req = PostJournalRequest.builder()
                .companyId(100L)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-101")
                .idempotencyKey("IDEMP-101")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        JournalDto dto = JournalDto.builder()
                .id(1L)
                .journalNumber("JRN-101")
                .companyId(100L)
                .postingStatus(PostingStatus.POSTED)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("100.00"))
                .totalCreditAmount(new BigDecimal("100.00"))
                .entryCount(2)
                .postedAt(LocalDateTime.now())
                .build();

        when(ledgerService.postJournal(any(PostJournalRequest.class), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/100/ledger/journals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.journalNumber").value("JRN-101"))
                .andExpect(jsonPath("$.data.postingStatus").value("POSTED"));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/ledger/journals: Search journals")
    void testSearchJournals() throws Exception {
        JournalDto dto = JournalDto.builder()
                .id(1L)
                .journalNumber("JRN-101")
                .companyId(100L)
                .postingStatus(PostingStatus.POSTED)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("100.00"))
                .totalCreditAmount(new BigDecimal("100.00"))
                .entryCount(2)
                .build();

        when(ledgerService.searchJournals(eq(100L), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto)));

        mockMvc.perform(get("/api/v1/companies/100/ledger/journals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].journalNumber").value("JRN-101"));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/ledger/journals/{id}/compensate: Compensate journal")
    void testCompensateJournal() throws Exception {
        CompensateJournalRequest req = new CompensateJournalRequest("Erroneous deposit cancelled");

        JournalDto reversalDto = JournalDto.builder()
                .id(2L)
                .journalNumber("JRN-REV-101")
                .companyId(100L)
                .postingStatus(PostingStatus.POSTED)
                .reversalOfJournalId(1L)
                .compensationReason("Erroneous deposit cancelled")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("100.00"))
                .totalCreditAmount(new BigDecimal("100.00"))
                .build();

        when(ledgerService.compensateJournal(eq(100L), eq(1L), any(), any())).thenReturn(reversalDto);

        mockMvc.perform(post("/api/v1/companies/100/ledger/journals/1/compensate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.journalNumber").value("JRN-REV-101"))
                .andExpect(jsonPath("$.data.reversalOfJournalId").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/ledger/balances: Retrieve account balances")
    void testGetAccountBalances() throws Exception {
        AccountBalanceSummaryDto bal = AccountBalanceSummaryDto.builder()
                .companyId(100L)
                .accountCode("1010-CASH-ESCROW")
                .accountName("Cash & Escrow Clearing Account")
                .currency("USD")
                .totalDebit(new BigDecimal("5000.00"))
                .totalCredit(BigDecimal.ZERO)
                .netBalance(new BigDecimal("5000.00"))
                .build();

        when(ledgerService.getCompanyAccountBalances(100L)).thenReturn(List.of(bal));

        mockMvc.perform(get("/api/v1/companies/100/ledger/balances"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].accountCode").value("1010-CASH-ESCROW"))
                .andExpect(jsonPath("$.data[0].netBalance").value(5000.00));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/ledger/journals/validate: Dry run validation")
    void testValidateJournal() throws Exception {
        PostJournalRequest req = PostJournalRequest.builder()
                .companyId(100L)
                .sourceModule("TEST")
                .sourceEventReference("VAL-1")
                .idempotencyKey("IDEMP-VAL-1")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        ValidateJournalResultDto valResult = ValidateJournalResultDto.builder()
                .valid(true)
                .errors(List.of())
                .totalDebitAmount(new BigDecimal("100.00"))
                .totalCreditAmount(new BigDecimal("100.00"))
                .currency("USD")
                .entryCount(2)
                .build();

        when(ledgerService.validateProposedJournal(any(PostJournalRequest.class))).thenReturn(valResult);

        mockMvc.perform(post("/api/v1/companies/100/ledger/journals/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.entryCount").value(2));
    }

    @Test
    @DisplayName("POST /api/v1/companies/{companyId}/ledger/journals/classified: Post classified transaction")
    void testPostClassifiedTransaction() throws Exception {
        PostClassifiedTransactionRequest req = PostClassifiedTransactionRequest.builder()
                .companyId(100L)
                .classificationCode("BOUNTY_RESERVATION")
                .sourceModule("CAMPAIGN_BUDGET")
                .sourceEventReference("RES-101")
                .idempotencyKey("IDEMP-CLS-101")
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .build();

        JournalDto dto = JournalDto.builder()
                .id(10L)
                .journalNumber("JRN-CLS-101")
                .companyId(100L)
                .postingStatus(PostingStatus.POSTED)
                .classificationCode("BOUNTY_RESERVATION")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("500.00"))
                .totalCreditAmount(new BigDecimal("500.00"))
                .entryCount(2)
                .build();

        when(ledgerService.postClassifiedTransaction(any(PostClassifiedTransactionRequest.class), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/100/ledger/journals/classified")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.journalNumber").value("JRN-CLS-101"))
                .andExpect(jsonPath("$.data.classificationCode").value("BOUNTY_RESERVATION"));
    }
}

