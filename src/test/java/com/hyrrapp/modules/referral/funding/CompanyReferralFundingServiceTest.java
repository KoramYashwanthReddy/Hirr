package com.hyrrapp.modules.referral.funding;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.funding.dto.*;
import com.hyrrapp.modules.referral.funding.entity.*;
import com.hyrrapp.modules.referral.funding.enums.FundingAccountStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingMethod;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import com.hyrrapp.modules.referral.funding.repository.*;
import com.hyrrapp.modules.referral.funding.service.impl.CompanyReferralFundingServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 37: Company Referral Funding & Available Balance Service Tests")
class CompanyReferralFundingServiceTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;
    @Mock
    private CompanyReferralFundingAccountRepository accountRepository;
    @Mock
    private CompanyReferralFundingTransactionRepository transactionRepository;
    @Mock
    private CompanyReferralFundingIdempotencyRepository idempotencyRepository;
    @Mock
    private CompanyReferralBalanceAuditLogRepository auditLogRepository;
    @Mock
    private DomainEventPublisher eventPublisher;
    private com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService currencyPrecisionService;

    private ObjectMapper objectMapper;
    private CompanyReferralFundingServiceImpl service;

    private final Long companyId = 100L;
    private final Long userId = 200L;
    private Authentication ownerAuth;
    private Authentication recruiterAuth;
    private Authentication superAdminAuth;

    private User ownerUser;
    private User recruiterUser;
    private User superAdminUser;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        currencyPrecisionService = new com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl(
                mock(com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository.class));
        service = new CompanyReferralFundingServiceImpl(
                companyRepository,
                companyMemberRepository,
                userRepository,
                accountRepository,
                transactionRepository,
                idempotencyRepository,
                auditLogRepository,
                eventPublisher,
                objectMapper,
                currencyPrecisionService
        );

        UserPrincipal ownerPrincipal = UserPrincipal.builder()
                .id(userId)
                .email("owner@corp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        ownerAuth = new UsernamePasswordAuthenticationToken(ownerPrincipal, null, ownerPrincipal.getAuthorities());

        UserPrincipal recruiterPrincipal = UserPrincipal.builder()
                .id(201L)
                .email("recruiter@corp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        recruiterAuth = new UsernamePasswordAuthenticationToken(recruiterPrincipal, null, recruiterPrincipal.getAuthorities());

        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        ownerUser = new User();
        ownerUser.setId(userId);
        ownerUser.setEmail("owner@corp.com");
        ownerUser.setRole(Role.USER);

        recruiterUser = new User();
        recruiterUser.setId(201L);
        recruiterUser.setEmail("recruiter@corp.com");
        recruiterUser.setRole(Role.USER);

        superAdminUser = new User();
        superAdminUser.setId(999L);
        superAdminUser.setEmail("admin@hyrrapp.com");
        superAdminUser.setRole(Role.SUPER_ADMIN);
    }

    private Company createMockCompany() {
        Company company = new Company();
        company.setId(companyId);
        company.setName("Acme Tech");
        return company;
    }

    private CompanyMember createMember(Long uId, CompanyRole role) {
        CompanyMember member = new CompanyMember();
        member.setId(500L);
        member.setCompanyId(companyId);
        member.setUserId(uId);
        member.setRole(role);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        return member;
    }

    private CompanyReferralFundingAccountEntity createMockAccount(BigDecimal total, BigDecimal reserved, BigDecimal restricted) {
        return CompanyReferralFundingAccountEntity.builder()
                .id(1L)
                .companyId(companyId)
                .currency("USD")
                .totalFundedBalance(total)
                .reservedBalance(reserved)
                .restrictedBalance(restricted)
                .availableBalance(total.subtract(reserved).subtract(restricted))
                .status(FundingAccountStatus.ACTIVE)
                .version(1L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    // ── 1. Account Creation and Balance Inquiries ──

    @Test
    @DisplayName("Should create account with zero balances and strict math when none exists")
    void shouldCreateAccountWhenNoneExists() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));
        when(accountRepository.findByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.empty());
        when(accountRepository.save(any(CompanyReferralFundingAccountEntity.class))).thenAnswer(inv -> {
            CompanyReferralFundingAccountEntity entity = inv.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        CompanyReferralFundingAccountDto result = service.getOrCreateFundingAccount(companyId, "USD", ownerAuth);

        assertNotNull(result);
        assertEquals(companyId, result.getCompanyId());
        assertEquals("USD", result.getCurrency());
        assertEquals(0, result.getTotalFundedBalance().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.getAvailableBalance().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.getReservedBalance().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.getRestrictedBalance().compareTo(BigDecimal.ZERO));
        assertEquals(FundingAccountStatus.ACTIVE, result.getStatus());
        verify(accountRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Should return accurate available balance math (total - reserved - restricted)")
    void shouldReturnAccurateBalanceMath() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));

        CompanyReferralFundingAccountEntity account = createMockAccount(
                new BigDecimal("15000.00"),
                new BigDecimal("3000.00"),
                new BigDecimal("500.00")
        );
        when(accountRepository.findByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(account));

        CompanyReferralBalanceDto balance = service.getFundingBalance(companyId, "USD", ownerAuth);

        assertNotNull(balance);
        assertEquals(new BigDecimal("15000.00"), balance.getTotalFundedBalance());
        assertEquals(new BigDecimal("3000.00"), balance.getReservedBalance());
        assertEquals(new BigDecimal("500.00"), balance.getRestrictedBalance());
        assertEquals(new BigDecimal("11500.00"), balance.getAvailableBalance());
    }

    // ── 2. Multi-Tenant and Role Authorization ──

    @Test
    @DisplayName("Should reject Recruiter or Hiring Manager from funding operations")
    void shouldRejectRecruiter() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("recruiter@corp.com")).thenReturn(Optional.of(recruiterUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 201L))
                .thenReturn(Optional.of(createMember(201L, CompanyRole.RECRUITER)));

        assertThrows(AccessDeniedException.class, () ->
                service.getFundingBalance(companyId, "USD", recruiterAuth)
        );
    }

    @Test
    @DisplayName("Should allow Super Admin to inspect accounts cross-tenant")
    void shouldAllowSuperAdmin() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("admin@hyrrapp.com")).thenReturn(Optional.of(superAdminUser));
        CompanyReferralFundingAccountEntity account = createMockAccount(
                new BigDecimal("5000.00"), BigDecimal.ZERO, BigDecimal.ZERO
        );
        when(accountRepository.findByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(account));

        CompanyReferralBalanceDto balance = service.getFundingBalance(companyId, "USD", superAdminAuth);
        assertNotNull(balance);
        assertEquals(new BigDecimal("5000.00"), balance.getAvailableBalance());
    }

    @Test
    @DisplayName("Should reject user with no membership in target company")
    void shouldRejectNonMember() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                service.getOrCreateFundingAccount(companyId, "USD", ownerAuth)
        );
    }

    // ── 3. Funding Initiation and Monetary Precision ──

    @Test
    @DisplayName("Should reject invalid amounts (negative, zero, or scale > 2)")
    void shouldRejectInvalidAmounts() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));

        InitiateFundingRequest req1 = InitiateFundingRequest.builder()
                .amount(new BigDecimal("0.50"))
                .currency("USD")
                .idempotencyKey("key-1")
                .build();
        assertThrows(BadRequestException.class, () -> service.initiateFundingTransaction(companyId, req1, ownerAuth));

        InitiateFundingRequest req2 = InitiateFundingRequest.builder()
                .amount(new BigDecimal("100.555"))
                .currency("USD")
                .idempotencyKey("key-2")
                .build();
        assertThrows(BadRequestException.class, () -> service.initiateFundingTransaction(companyId, req2, ownerAuth));
    }

    @Test
    @DisplayName("Should initiate funding and save idempotency record")
    void shouldInitiateFundingSuccessfully() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));
        when(idempotencyRepository.findByIdempotencyKey("key-valid-1"))
                .thenReturn(Optional.empty());

        CompanyReferralFundingAccountEntity account = createMockAccount(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        when(accountRepository.findByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(account));
        when(transactionRepository.save(any(CompanyReferralFundingTransactionEntity.class))).thenAnswer(inv -> {
            CompanyReferralFundingTransactionEntity tx = inv.getArgument(0);
            tx.setId(55L);
            return tx;
        });

        InitiateFundingRequest request = InitiateFundingRequest.builder()
                .amount(new BigDecimal("5000.00"))
                .currency("USD")
                .fundingMethod(FundingMethod.ACH_TRANSFER)
                .idempotencyKey("key-valid-1")
                .notes("Initial bounty pool deposit")
                .build();

        CompanyReferralFundingTransactionDto txDto = service.initiateFundingTransaction(companyId, request, ownerAuth);

        assertNotNull(txDto);
        assertEquals(new BigDecimal("5000.00"), txDto.getAmount());
        assertEquals(FundingTransactionStatus.INITIATED, txDto.getStatus());
        assertEquals(FundingMethod.ACH_TRANSFER, txDto.getFundingMethod());
        verify(idempotencyRepository, times(1)).save(any(CompanyReferralFundingIdempotencyEntity.class));
        verify(eventPublisher, times(1)).publish(any());
    }

    @Test
    @DisplayName("Should return existing transaction when idempotency key is replayed")
    void shouldReturnExistingWhenIdempotentReplay() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));

        CompanyReferralFundingIdempotencyEntity existingIdemp = CompanyReferralFundingIdempotencyEntity.builder()
                .id(1L)
                .companyId(companyId)
                .idempotencyKey("dup-key")
                .transactionReference("TXN-REF-12345")
                .requestHash("hash")
                .status(FundingTransactionStatus.INITIATED.name())
                .build();
        when(idempotencyRepository.findByIdempotencyKey("dup-key"))
                .thenReturn(Optional.of(existingIdemp));

        CompanyReferralFundingAccountEntity account = createMockAccount(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        CompanyReferralFundingTransactionEntity existingTx = CompanyReferralFundingTransactionEntity.builder()
                .id(55L)
                .companyId(companyId)
                .fundingAccount(account)
                .transactionReference("TXN-REF-12345")
                .amount(new BigDecimal("2000.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.INITIATED)
                .build();
        when(transactionRepository.findByTransactionReference("TXN-REF-12345"))
                .thenReturn(Optional.of(existingTx));

        InitiateFundingRequest req = InitiateFundingRequest.builder()
                .amount(new BigDecimal("2000.00"))
                .currency("USD")
                .idempotencyKey("dup-key")
                .build();

        CompanyReferralFundingTransactionDto result = service.initiateFundingTransaction(companyId, req, ownerAuth);

        assertNotNull(result);
        assertEquals("TXN-REF-12345", result.getTransactionReference());
        verify(transactionRepository, never()).save(any());
    }

    // ── 4. Confirmation, Credit Execution & Audit Logging ──

    @Test
    @DisplayName("Should confirm funding with lock, update balance math and write audit log")
    void shouldConfirmFundingSuccessfully() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));

        CompanyReferralFundingAccountEntity lockedAccount = createMockAccount(
                new BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO
        );

        CompanyReferralFundingTransactionEntity tx = CompanyReferralFundingTransactionEntity.builder()
                .id(101L)
                .companyId(companyId)
                .fundingAccount(lockedAccount)
                .transactionReference("TX-CONF-1")
                .amount(new BigDecimal("2500.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.INITIATED)
                .fundingMethod(FundingMethod.GATEWAY_CHECKOUT)
                .build();

        when(transactionRepository.findByTransactionReference("TX-CONF-1"))
                .thenReturn(Optional.of(tx));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(lockedAccount));
        when(transactionRepository.save(any(CompanyReferralFundingTransactionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ConfirmFundingRequest req = ConfirmFundingRequest.builder()
                .gatewayPaymentId("gw-ch-999")
                .verificationNotes("Webhook confirmed charge")
                .build();

        CompanyReferralFundingTransactionDto confirmed = service.confirmFundingTransaction(companyId, "TX-CONF-1", req, ownerAuth);

        assertNotNull(confirmed);
        assertEquals(FundingTransactionStatus.SUCCEEDED, confirmed.getStatus());
        assertEquals("gw-ch-999", confirmed.getGatewayPaymentId());

        assertEquals(new BigDecimal("3500.00"), lockedAccount.getTotalFundedBalance());
        assertEquals(new BigDecimal("3500.00"), lockedAccount.getAvailableBalance());

        verify(accountRepository, times(1)).save(lockedAccount);
        verify(transactionRepository, times(1)).save(tx);
        verify(auditLogRepository, times(1)).save(any(CompanyReferralBalanceAuditLogEntity.class));
        verify(eventPublisher, times(1)).publish(any());
    }

    @Test
    @DisplayName("Should handle duplicate confirmation idempotently without double-crediting")
    void shouldHandleDuplicateConfirmation() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));

        CompanyReferralFundingAccountEntity account = createMockAccount(new BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO);
        CompanyReferralFundingTransactionEntity alreadySucceededTx = CompanyReferralFundingTransactionEntity.builder()
                .id(101L)
                .companyId(companyId)
                .fundingAccount(account)
                .transactionReference("TX-ALREADY-DONE")
                .amount(new BigDecimal("1000.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.SUCCEEDED)
                .build();

        when(transactionRepository.findByTransactionReference("TX-ALREADY-DONE"))
                .thenReturn(Optional.of(alreadySucceededTx));

        ConfirmFundingRequest req = ConfirmFundingRequest.builder()
                .gatewayPaymentId("gw-pay-123")
                .build();
        CompanyReferralFundingTransactionDto result = service.confirmFundingTransaction(companyId, "TX-ALREADY-DONE", req, ownerAuth);

        assertEquals(FundingTransactionStatus.SUCCEEDED, result.getStatus());
        verify(accountRepository, never()).findWithLockById(any());
        verify(accountRepository, never()).save(any());
    }

    // ── 5. Module 38 Campaign Reservation Hooks ──

    @Test
    @DisplayName("Should reserve funds when available balance is sufficient")
    void shouldReserveFundsWhenSufficient() {
        CompanyReferralFundingAccountEntity account = createMockAccount(
                new BigDecimal("10000.00"),
                new BigDecimal("2000.00"),
                BigDecimal.ZERO
        );
        when(accountRepository.findWithLockByCompanyIdAndCurrency(companyId, "USD"))
                .thenReturn(Optional.of(account));

        service.reserveFunds(companyId, "USD", new BigDecimal("3000.00"), "Campaign Launch Reserved");

        assertEquals(new BigDecimal("5000.00"), account.getReservedBalance());
        assertEquals(new BigDecimal("5000.00"), account.getAvailableBalance());
        verify(accountRepository, times(1)).save(account);
        verify(auditLogRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Should fail reservation when available balance is insufficient")
    void shouldFailReservationWhenInsufficient() {
        CompanyReferralFundingAccountEntity account = createMockAccount(
                new BigDecimal("5000.00"),
                new BigDecimal("4000.00"),
                BigDecimal.ZERO
        );
        when(accountRepository.findWithLockByCompanyIdAndCurrency(companyId, "USD"))
                .thenReturn(Optional.of(account));

        assertThrows(IllegalStateException.class, () ->
                service.reserveFunds(companyId, "USD", new BigDecimal("2000.00"), "Over-allocation attempt")
        );
        assertEquals(new BigDecimal("4000.00"), account.getReservedBalance());
        assertEquals(new BigDecimal("1000.00"), account.getAvailableBalance());
        verify(accountRepository, never()).save(account);
    }

    @Test
    @DisplayName("Should release reservation back to available balance")
    void shouldReleaseReservation() {
        CompanyReferralFundingAccountEntity account = createMockAccount(
                new BigDecimal("10000.00"),
                new BigDecimal("3000.00"),
                BigDecimal.ZERO
        );
        when(accountRepository.findWithLockByCompanyIdAndCurrency(companyId, "USD"))
                .thenReturn(Optional.of(account));

        service.releaseReservation(companyId, "USD", new BigDecimal("1500.00"), "Campaign Completed Release");

        assertEquals(new BigDecimal("1500.00"), account.getReservedBalance());
        assertEquals(new BigDecimal("8500.00"), account.getAvailableBalance());
        verify(accountRepository, times(1)).save(account);
        verify(auditLogRepository, times(1)).save(any());
    }

    // ── 6. Manual Balance Adjustments ──

    @Test
    @DisplayName("Should permit Super Admin to credit balance via adjustment")
    void shouldAllowAdminAdjustmentCredit() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("admin@hyrrapp.com")).thenReturn(Optional.of(superAdminUser));

        CompanyReferralFundingAccountEntity account = createMockAccount(
                new BigDecimal("2000.00"), BigDecimal.ZERO, BigDecimal.ZERO
        );
        when(accountRepository.findWithLockByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(account));
        when(accountRepository.save(any(CompanyReferralFundingAccountEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AdjustBalanceRequest req = AdjustBalanceRequest.builder()
                .adjustmentType(FundingTransactionType.ADJUSTMENT)
                .amount(new BigDecimal("1000.00"))
                .currency("USD")
                .reason("Goodwill grant from executive team")
                .build();

        CompanyReferralFundingAccountDto adjDto = service.adjustBalance(companyId, req, superAdminAuth);

        assertNotNull(adjDto);
        assertEquals(new BigDecimal("3000.00"), account.getTotalFundedBalance());
        assertEquals(new BigDecimal("3000.00"), account.getAvailableBalance());
        verify(auditLogRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Should reject manual adjustment by Company Owner (only ADMIN allowed)")
    void shouldRejectOwnerForManualAdjustment() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(createMockCompany()));
        when(userRepository.findByEmail("owner@corp.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(createMember(userId, CompanyRole.COMPANY_OWNER)));

        AdjustBalanceRequest req = AdjustBalanceRequest.builder()
                .adjustmentType(FundingTransactionType.ADJUSTMENT)
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .reason("Attempted self adjustment")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                service.adjustBalance(companyId, req, ownerAuth)
        );
    }
}
