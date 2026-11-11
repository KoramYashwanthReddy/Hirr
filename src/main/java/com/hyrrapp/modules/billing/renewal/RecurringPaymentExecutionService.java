package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentErrorCategory;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderException;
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

        // Delegate genuine recurring charge to provider adapter. Once this call
        // begins, an unclassified exception cannot prove that the provider did not
        // collect the payment. Only typed, definitive rejections may be retried.
        try {
            return adapter.chargeRecurring(request);
        } catch (PaymentProviderException e) {
            PaymentErrorCategory category = e.getCategory();
            boolean paymentDeclined = category == PaymentErrorCategory.PAYMENT_DECLINED;
            boolean outcomeUnknown = !paymentDeclined && (e.isTransientError()
                    || category == PaymentErrorCategory.MALFORMED_RESPONSE
                    || category == PaymentErrorCategory.STATUS_UNKNOWN);
            log.error("Recurring charge provider exception for sub {}: category={}, outcomeUnknown={}",
                    request.getSubscriptionId(), category, outcomeUnknown);
            return RecurringPaymentResult.builder()
                    .provider(providerType)
                    .status(outcomeUnknown ? PaymentNormalizedStatus.ORDER_PENDING : PaymentNormalizedStatus.FAILED)
                    .timeoutOrUnknown(outcomeUnknown)
                    .failureCategory(outcomeUnknown
                            ? RenewalFailureCategory.PROVIDER_TIMEOUT
                            : paymentDeclined ? RenewalFailureCategory.PROVIDER_DECLINED : RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason(outcomeUnknown
                            ? "Provider outcome is ambiguous; reconciliation is required before retry"
                            : paymentDeclined ? "Provider definitively declined the recurring payment"
                            : "Provider rejected the recurring payment request")
                    .build();
        } catch (Exception e) {
            if (hasCause(e, InterruptedException.class)) {
                Thread.currentThread().interrupt();
            }
            log.error("Unexpected recurring charge exception for sub {}; outcome is unknown, exceptionType={}",
                    request.getSubscriptionId(), e.getClass().getSimpleName());
            return RecurringPaymentResult.builder()
                    .provider(providerType)
                    .status(PaymentNormalizedStatus.ORDER_PENDING)
                    .timeoutOrUnknown(true)
                    .failureCategory(RenewalFailureCategory.PROVIDER_TIMEOUT)
                    .failureReason("Provider outcome is unknown after an unexpected error; reconciliation is required before retry")
                    .build();
        }
    }

    private boolean hasCause(Throwable error, Class<? extends Throwable> type) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return true;
            }
        }
        return false;
    }
}
