package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SuperAdminBillingServiceTest {

    @Mock
    private SubscriptionPlanRepository planRepository;
    @Mock
    private AddonProductRepository addonRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private RefundRepository refundRepository;
    @Mock
    private BillingSettingRepository settingRepository;
    @Mock
    private BillingAuditLogRepository auditLogRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RazorpayHelperService razorpayHelper;
    @Mock
    private BillingNotificationService billingNotificationService;

    private SuperAdminBillingService billingService;

    @BeforeEach
    void setUp() {
        billingService = new SuperAdminBillingService(
                planRepository,
                addonRepository,
                subscriptionRepository,
                transactionRepository,
                invoiceRepository,
                refundRepository,
                settingRepository,
                auditLogRepository,
                companyRepository,
                userRepository,
                razorpayHelper,
                billingNotificationService
        );
    }

    @Test
    @DisplayName("Should create subscription plan with decimal-safe price")
    void testCreatePlanSuccess() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("name", "Pro Test Plan");
        payload.put("code", "pro-test-plan");
        payload.put("audience", "COMPANY");
        payload.put("billingInterval", "MONTHLY");
        payload.put("price", "4999");
        payload.put("features", List.of("Feature A", "Feature B"));

        when(planRepository.findByCode("pro-test-plan")).thenReturn(Optional.empty());
        when(planRepository.save(any(SubscriptionPlanEntity.class))).thenAnswer(i -> {
            SubscriptionPlanEntity entity = i.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        SubscriptionPlanEntity created = billingService.createPlan(payload, "admin@hyrrapp.com");

        assertNotNull(created);
        assertEquals("Pro Test Plan", created.getName());
        assertEquals("pro-test-plan", created.getCode());
        assertEquals(new BigDecimal("4999"), created.getPrice());
        verify(planRepository, times(1)).save(any(SubscriptionPlanEntity.class));
    }

    @Test
    @DisplayName("Should reject plan creation if duplicate code exists")
    void testCreatePlanDuplicateCodeThrows() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("name", "Duplicate Plan");
        payload.put("code", "existing-code");

        when(planRepository.findByCode("existing-code")).thenReturn(Optional.of(new SubscriptionPlanEntity()));

        assertThrows(IllegalArgumentException.class, () -> billingService.createPlan(payload, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Should mask secrets when retrieving billing settings")
    void testGetSettingsSecretMasking() {
        BillingSettingEntity secretSetting = BillingSettingEntity.builder()
                .settingKey("razorpay_key_secret")
                .settingValue("super_secret_key_12345")
                .category("PAYMENT")
                .isSecret(true)
                .build();

        when(settingRepository.findAll()).thenReturn(List.of(secretSetting));

        Map<String, Object> settings = billingService.getBillingSettings();

        assertEquals("••••••••", settings.get("razorpay_key_secret"));
    }

    @Test
    @DisplayName("Should process refund successfully for succeeded transaction")
    void testProcessRefundSuccess() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(100L)
                .transactionNo("TXN-100")
                .customerId(1L)
                .customerType(PlanAudience.COMPANY)
                .amount(new BigDecimal("6999"))
                .currency("INR")
                .status(TransactionStatus.SUCCEEDED)
                .build();

        when(transactionRepository.findById(100L)).thenReturn(Optional.of(tx));
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> {
            RefundEntity r = i.getArgument(0);
            r.setId(1L);
            return r;
        });

        RefundEntity refund = billingService.processRefund(100L, new BigDecimal("6999"), "Customer request", "admin@hyrrapp.com");

        assertNotNull(refund);
        assertEquals(new BigDecimal("6999"), refund.getAmount());
        assertEquals(TransactionStatus.REFUNDED, tx.getStatus());
        verify(transactionRepository, times(1)).save(tx);
    }
}
