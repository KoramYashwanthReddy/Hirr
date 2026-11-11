package com.hyrrapp.modules.referral.ledger.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.entity.ReferralFinancialTransactionClassificationEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountMappingEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import com.hyrrapp.modules.referral.ledger.enums.MappingStatus;
import com.hyrrapp.modules.referral.ledger.enums.TransactionClassificationStatus;
import com.hyrrapp.modules.referral.ledger.repository.ReferralFinancialTransactionClassificationRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountMappingRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.service.impl.ReferralLedgerAccountServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralLedgerAccountServiceTest {

    @Mock
    private ReferralLedgerAccountRepository accountRepository;

    @Mock
    private ReferralFinancialTransactionClassificationRepository classificationRepository;

    @Mock
    private ReferralLedgerAccountMappingRepository mappingRepository;

    @Mock
    private ReferralLedgerAuditLogRepository auditLogRepository;

    @Mock
    private ReferralLedgerEntryRepository entryRepository;

    @Mock
    private CurrencyPrecisionService currencyPrecisionService;

    @Mock
    private DomainEventPublisher eventPublisher;

    @InjectMocks
    private ReferralLedgerAccountServiceImpl accountService;

    private Long companyId = 100L;
    private Long actorUserId = 1L;

    @BeforeEach
    void setUp() {
        lenient().doNothing().when(currencyPrecisionService).validateSupportedCurrency(anyString());
        lenient().doNothing().when(currencyPrecisionService).assertSameCurrency(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Account Creation: Create root account successfully")
    void testCreateRootAccount_Success() {
        CreateLedgerAccountRequest req = CreateLedgerAccountRequest.builder()
                .accountCode("1000-ASSETS")
                .accountName("Assets Group")
                .accountType(AccountType.ASSET)
                .isPostingAllowed(false)
                .currency("USD")
                .build();

        when(accountRepository.existsByAccountCodeAndCompany("1000-ASSETS", companyId)).thenReturn(false);
        when(accountRepository.save(any(ReferralLedgerAccountEntity.class))).thenAnswer(i -> {
            ReferralLedgerAccountEntity a = i.getArgument(0);
            a.setId(1L);
            return a;
        });

        LedgerAccountDto result = accountService.createAccount(companyId, req, actorUserId);

        assertNotNull(result);
        assertEquals("1000-ASSETS", result.getAccountCode());
        assertEquals("/1000-ASSETS/", result.getAccountPath());
        assertFalse(result.getIsPostingAllowed());
    }

    @Test
    @DisplayName("Account Hierarchy: Create child account under parent successfully")
    void testCreateChildAccount_Success() {
        ReferralLedgerAccountEntity parent = ReferralLedgerAccountEntity.builder()
                .id(1L)
                .accountCode("1000-ASSETS")
                .accountPath("/1000-ASSETS/")
                .companyId(companyId)
                .build();

        CreateLedgerAccountRequest req = CreateLedgerAccountRequest.builder()
                .accountCode("1010-CASH")
                .accountName("Cash Clearing")
                .accountType(AccountType.ASSET)
                .parentAccountId(1L)
                .isPostingAllowed(true)
                .currency("USD")
                .build();

        when(accountRepository.existsByAccountCodeAndCompany("1010-CASH", companyId)).thenReturn(false);
        when(accountRepository.findById(1L)).thenReturn(Optional.of(parent));
        when(accountRepository.save(any(ReferralLedgerAccountEntity.class))).thenAnswer(i -> {
            ReferralLedgerAccountEntity a = i.getArgument(0);
            a.setId(2L);
            return a;
        });

        LedgerAccountDto result = accountService.createAccount(companyId, req, actorUserId);

        assertNotNull(result);
        assertEquals("1010-CASH", result.getAccountCode());
        assertEquals("/1000-ASSETS/1010-CASH/", result.getAccountPath());
        assertEquals(1L, result.getParentAccountId());
    }

    @Test
    @DisplayName("Account Creation: Reject duplicate account code")
    void testCreateAccount_DuplicateCode_ThrowsException() {
        CreateLedgerAccountRequest req = CreateLedgerAccountRequest.builder()
                .accountCode("1010-CASH")
                .accountName("Cash")
                .accountType(AccountType.ASSET)
                .build();

        when(accountRepository.existsByAccountCodeAndCompany("1010-CASH", companyId)).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.createAccount(companyId, req, actorUserId));
        assertEquals(ErrorCode.DUPLICATE_ACCOUNT_CODE, ex.getErrorCode());
    }

    @Test
    @DisplayName("Account Hierarchy: Reject cross-tenant parent assignment")
    void testCreateAccount_CrossTenantParent_ThrowsException() {
        ReferralLedgerAccountEntity otherCompanyParent = ReferralLedgerAccountEntity.builder()
                .id(99L)
                .accountCode("OTHER-ROOT")
                .companyId(999L) // Different company!
                .build();

        CreateLedgerAccountRequest req = CreateLedgerAccountRequest.builder()
                .accountCode("2010-FUNDS")
                .accountName("Funds")
                .accountType(AccountType.LIABILITY)
                .parentAccountId(99L)
                .build();

        when(accountRepository.existsByAccountCodeAndCompany("2010-FUNDS", companyId)).thenReturn(false);
        when(accountRepository.findById(99L)).thenReturn(Optional.of(otherCompanyParent));

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.createAccount(companyId, req, actorUserId));
        assertEquals(ErrorCode.INVALID_ACCOUNT_PARENT, ex.getErrorCode());
    }

    @Test
    @DisplayName("Account Hierarchy: Reject circular reparenting to self")
    void testReparent_SelfParent_ThrowsException() {
        ReferralLedgerAccountEntity current = ReferralLedgerAccountEntity.builder()
                .id(10L)
                .accountCode("1010")
                .companyId(companyId)
                .parentAccountId(1L)
                .accountPath("/1000/1010/")
                .build();

        when(accountRepository.findById(10L)).thenReturn(Optional.of(current));

        UpdateLedgerAccountRequest req = UpdateLedgerAccountRequest.builder()
                .parentAccountId(10L) // Self!
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.updateAccount(companyId, 10L, req, actorUserId));
        assertEquals(ErrorCode.CIRCULAR_ACCOUNT_HIERARCHY, ex.getErrorCode());
    }

    @Test
    @DisplayName("Account Hierarchy: Reject reparenting to own descendant")
    void testReparent_DescendantParent_ThrowsException() {
        ReferralLedgerAccountEntity current = ReferralLedgerAccountEntity.builder()
                .id(10L)
                .accountCode("1000-PARENT")
                .companyId(companyId)
                .accountPath("/1000-PARENT/")
                .build();

        ReferralLedgerAccountEntity descendant = ReferralLedgerAccountEntity.builder()
                .id(20L)
                .accountCode("1010-CHILD")
                .companyId(companyId)
                .accountPath("/1000-PARENT/1010-CHILD/") // Descendant!
                .build();

        when(accountRepository.findById(10L)).thenReturn(Optional.of(current));
        when(accountRepository.findById(20L)).thenReturn(Optional.of(descendant));

        UpdateLedgerAccountRequest req = UpdateLedgerAccountRequest.builder()
                .parentAccountId(20L)
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.updateAccount(companyId, 10L, req, actorUserId));
        assertEquals(ErrorCode.CIRCULAR_ACCOUNT_HIERARCHY, ex.getErrorCode());
    }

    @Test
    @DisplayName("Account Deletion: Reject deletion of system standard accounts")
    void testDeleteAccount_SystemAccount_ThrowsException() {
        ReferralLedgerAccountEntity systemAccount = ReferralLedgerAccountEntity.builder()
                .id(1L)
                .accountCode("1010-CASH-ESCROW")
                .isSystemAccount(true)
                .companyId(null)
                .build();

        when(accountRepository.findById(1L)).thenReturn(Optional.of(systemAccount));

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.deleteAccount(null, 1L, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_CANNOT_BE_DELETED, ex.getErrorCode());
    }

    @Test
    @DisplayName("Account Deletion: Reject deletion of accounts referenced by posted ledger entries")
    void testDeleteAccount_ReferencedInLedger_ThrowsException() {
        ReferralLedgerAccountEntity account = ReferralLedgerAccountEntity.builder()
                .id(5L)
                .accountCode("CUSTOM-200")
                .isSystemAccount(false)
                .companyId(companyId)
                .build();

        when(accountRepository.findById(5L)).thenReturn(Optional.of(account));
        when(accountRepository.existsByParentAccountId(5L)).thenReturn(false);
        when(entryRepository.existsByAccountCode("CUSTOM-200")).thenReturn(true); // Referenced in ledger!

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.deleteAccount(companyId, 5L, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_CANNOT_BE_DELETED, ex.getErrorCode());
    }

    @Test
    @DisplayName("Account Tree: Build hierarchical tree from flat account list")
    void testGetAccountTree_Success() {
        ReferralLedgerAccountEntity root = ReferralLedgerAccountEntity.builder()
                .id(1L)
                .accountCode("1000-ASSETS")
                .accountName("Assets")
                .parentAccountId(null)
                .companyId(companyId)
                .build();

        ReferralLedgerAccountEntity child = ReferralLedgerAccountEntity.builder()
                .id(2L)
                .accountCode("1010-CASH")
                .accountName("Cash")
                .parentAccountId(1L)
                .companyId(companyId)
                .build();

        when(accountRepository.findByCompanyIdOrCompanyIdIsNullOrderByAccountCodeAsc(companyId)).thenReturn(List.of(root, child));

        List<LedgerAccountTreeNodeDto> tree = accountService.getAccountTree(companyId);

        assertNotNull(tree);
        assertEquals(1, tree.size());
        assertEquals("1000-ASSETS", tree.get(0).getAccountCode());
        assertEquals(1, tree.get(0).getChildren().size());
        assertEquals("1010-CASH", tree.get(0).getChildren().get(0).getAccountCode());
    }

    @Test
    @DisplayName("Transaction Mapping: Create and resolve account mapping successfully")
    void testCreateAndResolveMapping_Success() {
        ReferralFinancialTransactionClassificationEntity classification = ReferralFinancialTransactionClassificationEntity.builder()
                .id(1L)
                .classificationCode("COMPANY_FUNDING_DEPOSIT")
                .name("Funding Deposit")
                .status(TransactionClassificationStatus.ACTIVE)
                .sourceModule("REFERRAL_FUNDING")
                .build();

        ReferralLedgerAccountEntity debitAcct = ReferralLedgerAccountEntity.builder()
                .id(10L)
                .accountCode("1010-CASH")
                .accountName("Cash Clearing")
                .status(AccountStatus.ACTIVE)
                .isPostingAllowed(true)
                .build();

        ReferralLedgerAccountEntity creditAcct = ReferralLedgerAccountEntity.builder()
                .id(20L)
                .accountCode("2010-FUNDS")
                .accountName("Company Funds")
                .status(AccountStatus.ACTIVE)
                .isPostingAllowed(true)
                .build();

        when(classificationRepository.findByClassificationCode("COMPANY_FUNDING_DEPOSIT")).thenReturn(Optional.of(classification));
        when(accountRepository.findResolvableAccounts("1010-CASH", companyId)).thenReturn(List.of(debitAcct));
        when(accountRepository.findResolvableAccounts("2010-FUNDS", companyId)).thenReturn(List.of(creditAcct));
        when(mappingRepository.findMaxVersion("COMPANY_FUNDING_DEPOSIT", companyId)).thenReturn(0);

        when(mappingRepository.save(any(ReferralLedgerAccountMappingEntity.class))).thenAnswer(i -> {
            ReferralLedgerAccountMappingEntity m = i.getArgument(0);
            m.setId(100L);
            return m;
        });

        CreateAccountMappingRequest createReq = CreateAccountMappingRequest.builder()
                .classificationCode("COMPANY_FUNDING_DEPOSIT")
                .debitAccountCode("1010-CASH")
                .creditAccountCode("2010-FUNDS")
                .currency("USD")
                .build();

        AccountMappingDto created = accountService.createAccountMapping(companyId, createReq, actorUserId);

        assertNotNull(created);
        assertEquals(1, created.getVersionNumber());
        assertEquals(MappingStatus.ACTIVE, created.getStatus());

        // Now test resolution
        ReferralLedgerAccountMappingEntity mappingEntity = ReferralLedgerAccountMappingEntity.builder()
                .id(100L)
                .classificationCode("COMPANY_FUNDING_DEPOSIT")
                .companyId(companyId)
                .versionNumber(1)
                .debitAccountCode("1010-CASH")
                .creditAccountCode("2010-FUNDS")
                .currency("USD")
                .status(MappingStatus.ACTIVE)
                .build();

        when(mappingRepository.findActiveEffectiveMappings(eq("COMPANY_FUNDING_DEPOSIT"), eq(companyId), any(LocalDateTime.class)))
                .thenReturn(List.of(mappingEntity));

        ResolvedAccountMappingDto resolved = accountService.resolveMapping(companyId, "COMPANY_FUNDING_DEPOSIT", "USD");

        assertNotNull(resolved);
        assertEquals("1010-CASH", resolved.getDebitAccountCode());
        assertEquals("Cash Clearing", resolved.getDebitAccountName());
        assertEquals("2010-FUNDS", resolved.getCreditAccountCode());
        assertEquals("Company Funds", resolved.getCreditAccountName());
    }

    @Test
    @DisplayName("Transaction Mapping: Reject mapping with identical debit and credit accounts")
    void testCreateMapping_IdenticalDebitCredit_ThrowsException() {
        ReferralFinancialTransactionClassificationEntity classification = ReferralFinancialTransactionClassificationEntity.builder()
                .classificationCode("CIRCULAR_MAP")
                .status(TransactionClassificationStatus.ACTIVE)
                .build();

        when(classificationRepository.findByClassificationCode("CIRCULAR_MAP")).thenReturn(Optional.of(classification));

        CreateAccountMappingRequest req = CreateAccountMappingRequest.builder()
                .classificationCode("CIRCULAR_MAP")
                .debitAccountCode("1010-CASH")
                .creditAccountCode("1010-CASH") // Identical!
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.createAccountMapping(companyId, req, actorUserId));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    @DisplayName("Transaction Mapping: Resolution fails when classification is inactive")
    void testResolveMapping_InactiveClassification_ThrowsException() {
        ReferralFinancialTransactionClassificationEntity classification = ReferralFinancialTransactionClassificationEntity.builder()
                .classificationCode("OLD_EVENT")
                .status(TransactionClassificationStatus.INACTIVE) // Inactive!
                .build();

        when(classificationRepository.findByClassificationCode("OLD_EVENT")).thenReturn(Optional.of(classification));

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.resolveMapping(companyId, "OLD_EVENT", "USD"));
        assertEquals(ErrorCode.TRANSACTION_CLASSIFICATION_INACTIVE, ex.getErrorCode());
    }
}

