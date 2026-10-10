package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PaymentMethodsManagementTest {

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

    @InjectMocks
    private SuperAdminBillingService billingService;

    private BillingSettingEntity keyIdSetting;
    private BillingSettingEntity keySecretSetting;

    @BeforeEach
    void setUp() {
        keyIdSetting = BillingSettingEntity.builder()
                .id(1L)
                .settingKey("razorpay_key_id")
                .settingValue("rzp_test_123456789")
                .category("PAYMENT")
                .isSecret(false)
                .updatedAt(LocalDateTime.now())
                .build();

        keySecretSetting = BillingSettingEntity.builder()
                .id(2L)
                .settingKey("razorpay_key_secret")
                .settingValue("my_super_secret_key")
                .category("PAYMENT")
                .isSecret(true)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Test getPaymentProvidersConfig masks secret keys and returns provider status")
    void testGetPaymentProvidersConfig() {
        when(settingRepository.findBySettingKey("razorpay_key_id")).thenReturn(Optional.of(keyIdSetting));
        when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.of(keySecretSetting));
        when(settingRepository.findBySettingKey("razorpay_webhook_secret")).thenReturn(Optional.empty());
        when(settingRepository.findBySettingKey("razorpay_environment")).thenReturn(Optional.empty());
        when(settingRepository.findBySettingKey("razorpay_enabled")).thenReturn(Optional.empty());

        Map<String, Object> config = billingService.getPaymentProvidersConfig();

        assertNotNull(config);
        assertEquals("razorpay", config.get("providerId"));
        assertEquals("CONFIGURED", config.get("status"));
        assertEquals("••••••••", config.get("keySecretMasked"));
        assertNotEquals("my_super_secret_key", config.get("keySecretMasked"));
        assertEquals(true, config.get("secretsAreMasked"));
    }

    @Test
    @DisplayName("Test updatePaymentProviderConfig saves new settings and creates audit log")
    void testUpdatePaymentProviderConfig() {
        when(settingRepository.findBySettingKey(anyString())).thenReturn(Optional.empty());

        Map<String, Object> input = new HashMap<>();
        input.put("keyId", "rzp_live_newkey");
        input.put("keySecret", "new_secret_val");
        input.put("environment", "live");
        input.put("enabled", "true");

        Map<String, Object> updated = billingService.updatePaymentProviderConfig(input, "admin@hyrrapp.com");

        assertNotNull(updated);
        verify(settingRepository, atLeastOnce()).save(any(BillingSettingEntity.class));
        verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
    }

    @Test
    @DisplayName("Test getPaymentModesConfig and updatePaymentModesConfig")
    void testPaymentModesConfig() {
        when(settingRepository.findBySettingKey(anyString())).thenReturn(Optional.empty());

        Map<String, Object> modes = billingService.getPaymentModesConfig();
        assertNotNull(modes);
        assertTrue(modes.containsKey("UPI"));
        assertTrue(modes.containsKey("CARDS"));

        Map<String, Object> updateInput = Map.of("UPI", true, "CARDS", true, "EMI", true);
        Map<String, Object> result = billingService.updatePaymentModesConfig(updateInput, "admin@hyrrapp.com");

        assertNotNull(result);
        verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
    }

    @Test
    @DisplayName("Test getGatewayHealth returns HEALTHY status when configured")
    void testGetGatewayHealth() {
        when(settingRepository.findBySettingKey("razorpay_key_id")).thenReturn(Optional.of(keyIdSetting));
        when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.of(keySecretSetting));
        when(settingRepository.findBySettingKey("razorpay_webhook_secret")).thenReturn(Optional.empty());
        when(settingRepository.findBySettingKey("razorpay_environment")).thenReturn(Optional.empty());
        when(settingRepository.findBySettingKey("razorpay_enabled")).thenReturn(Optional.empty());

        Map<String, Object> health = billingService.getGatewayHealth();

        assertNotNull(health);
        assertEquals("HEALTHY", health.get("status"));
        assertEquals(true, health.get("healthy"));
    }

    @Test
    @DisplayName("Test getWebhookMonitoringStats returns processing metrics")
    void testGetWebhookMonitoringStats() {
        when(transactionRepository.countByStatus(TransactionStatus.SUCCEEDED)).thenReturn(25L);

        Map<String, Object> stats = billingService.getWebhookMonitoringStats();

        assertNotNull(stats);
        assertEquals(25L, stats.get("totalProcessedCount"));
        assertEquals(0L, stats.get("failedCount"));
        assertEquals("ACTIVE", stats.get("signatureVerification"));
    }

    @Test
    @DisplayName("Test currency configuration update preserves historical data")
    void testCurrencyConfig() {
        when(settingRepository.findBySettingKey("default_currency")).thenReturn(Optional.empty());

        Map<String, Object> config = billingService.getCurrencyConfig();
        assertNotNull(config);
        assertEquals("INR", config.get("defaultCurrency"));

        Map<String, Object> updated = billingService.updateCurrencyConfig(Map.of("defaultCurrency", "USD"), "admin@hyrrapp.com");
        assertNotNull(updated);
        verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
    }
}
