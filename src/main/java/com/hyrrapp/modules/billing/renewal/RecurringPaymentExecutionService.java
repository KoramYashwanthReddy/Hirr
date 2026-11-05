package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecurringPaymentExecutionService {

    private final PaymentProviderRegistry providerRegistry;

    @Autowired(required = false)
    private RazorpayHelperService razorpayHelper;

    public RecurringPaymentResult executeRecurringCharge(RecurringPaymentRequest request) {
        if (request == null) {
            return RecurringPaymentResult.builder()
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason("RecurringPaymentRequest cannot be null")
                    .build();
        }

        PaymentProviderType providerType = request.getProvider() != null ? request.getProvider() : PaymentProviderType.RAZORPAY;

        // Model & Enforce Mandate Authorization: Fail closed if neither mandate nor token is present
        String mandateId = request.getMandateId();
        String token = request.getPaymentMethodToken();
        if ((mandateId == null || mandateId.isBlank()) && (token == null || token.isBlank())) {
            log.warn("Cannot execute automated recurring charge without customer mandate or token for subId: {}",
                    request.getSubscriptionId());
            return RecurringPaymentResult.builder()
                    .provider(providerType)
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.MANDATE_INVALID)
                    .failureReason("No active customer mandate or payment token present for automated recurring debit")
                    .requiresCustomerAction(true)
                    .build();
        }

        PaymentProviderAdapter adapter = providerRegistry.getAdapter(providerType);
        if (adapter == null) {
            log.warn("Payment provider adapter not found for type: {}", providerType);
            return RecurringPaymentResult.builder()
                    .provider(providerType)
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason("Payment provider adapter not registered: " + providerType)
                    .build();
        }

        // Check if provider is enabled
        if (!adapter.isEnabled()) {
            return RecurringPaymentResult.builder()
                    .provider(providerType)
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason("Payment provider adapter is disabled")
                    .build();
        }

        // Delegate genuine recurring charge to provider adapter
        try {
            return adapter.chargeRecurring(request);
        } catch (Exception e) {
            log.error("Recurring charge failed for sub: {}", request.getSubscriptionId(), e);
            boolean isTimeout = e.getMessage() != null && e.getMessage().toLowerCase().contains("timeout");
            return RecurringPaymentResult.builder()
                    .provider(providerType)
                    .status(isTimeout ? PaymentNormalizedStatus.ORDER_PENDING : PaymentNormalizedStatus.FAILED)
                    .timeoutOrUnknown(isTimeout)
                    .failureCategory(isTimeout ? RenewalFailureCategory.PROVIDER_TIMEOUT : RenewalFailureCategory.PROVIDER_DECLINED)
                    .failureReason(e.getMessage())
                    .build();
        }
    }
}
