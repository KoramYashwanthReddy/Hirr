package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.renewal.RenewalFailureCategory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Centralized failure classifier that converts provider error codes, status results,
 * renewal failure categories, and network exceptions into normalized PaymentFailureClassification.
 */
@Component
public class PaymentFailureClassifier {

    public PaymentFailureClassification classify(String providerErrorCode, String rawMessage, PaymentNormalizedStatus normalizedStatus, Throwable ex) {
        LocalDateTime now = LocalDateTime.now();

        // 1. Check for timeout / network exception
        if (isNetworkOrTimeout(providerErrorCode, rawMessage, ex)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.UNKNOWN_PAYMENT_OUTCOME)
                    .retryable(false)
                    .customerActionRequired(false)
                    .unknownOutcome(true)
                    .nextPermittedAction(NextPermittedAction.RECONCILE)
                    .sanitizedCustomerMessage("We were unable to confirm your payment with your bank. Our systems are reconciling the transaction.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Network timeout or socket interruption before confirmation")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 2. Check for customer action required
        if (normalizedStatus == PaymentNormalizedStatus.REQUIRES_CUSTOMER_ACTION || isCustomerActionRequired(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.CUSTOMER_ACTION_REQUIRED)
                    .retryable(false)
                    .customerActionRequired(true)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.CUSTOMER_AUTHENTICATION)
                    .sanitizedCustomerMessage("Your bank requires additional authentication to complete this subscription renewal.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Customer authentication required by issuer")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 3. Check for expired payment method
        if (isPaymentMethodExpired(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PAYMENT_METHOD_EXPIRED)
                    .retryable(false)
                    .customerActionRequired(true)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.UPDATE_PAYMENT_METHOD)
                    .sanitizedCustomerMessage("The payment method on file has expired. Please update your payment details to maintain uninterrupted access.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Payment method expired")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 4. Check for revoked mandate / consent
        if (isMandateRevoked(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PAYMENT_METHOD_REVOKED)
                    .retryable(false)
                    .customerActionRequired(true)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.UPDATE_PAYMENT_METHOD)
                    .sanitizedCustomerMessage("Recurring payment authorization has been revoked or cancelled. Please re-authorize or update your payment method.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Mandate or recurring consent revoked")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 5. Check for insufficient funds
        if (isInsufficientFunds(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.INSUFFICIENT_FUNDS)
                    .retryable(true)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.RETRY)
                    .sanitizedCustomerMessage("Payment could not be completed due to insufficient funds. An automatic retry is scheduled.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Insufficient funds in customer account")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 6. Check for rate limiting
        if (isRateLimited(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PROVIDER_RATE_LIMITED)
                    .retryable(true)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.RETRY)
                    .sanitizedCustomerMessage("The payment gateway is temporarily busy. A retry will be attempted shortly.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Provider rate limit reached")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 7. Check for temporary provider failure
        if (isProviderTemporaryFailure(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PROVIDER_TEMPORARY_FAILURE)
                    .retryable(true)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.RETRY)
                    .sanitizedCustomerMessage("The payment gateway experienced a temporary issue. An automatic retry is scheduled.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Provider infrastructure temporary failure")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 8. Check for cryptographic verification failure
        if (isVerificationFailed(providerErrorCode, rawMessage)) {
            return PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PAYMENT_VERIFICATION_FAILED)
                    .retryable(false)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.NONE)
                    .sanitizedCustomerMessage("Payment verification could not be validated for security reasons.")
                    .diagnosticReason(rawMessage != null ? rawMessage : "Cryptographic signature or hash verification failed")
                    .providerErrorCode(providerErrorCode)
                    .timestamp(now)
                    .build();
        }

        // 9. Default confirmed decline
        return PaymentFailureClassification.builder()
                .category(PaymentFailureCategory.CONFIRMED_PAYMENT_DECLINED)
                .retryable(true)
                .customerActionRequired(false)
                .unknownOutcome(false)
                .nextPermittedAction(NextPermittedAction.RETRY)
                .sanitizedCustomerMessage("Payment was declined by your financial institution. An automatic retry will be attempted.")
                .diagnosticReason(rawMessage != null ? rawMessage : "Payment declined by issuing bank")
                .providerErrorCode(providerErrorCode)
                .timestamp(now)
                .build();
    }

    public PaymentFailureClassification classifyRenewalFailure(RenewalFailureCategory renewalCategory, String rawReason) {
        if (renewalCategory == null) {
            return classify(null, rawReason, null, null);
        }

        LocalDateTime now = LocalDateTime.now();
        return switch (renewalCategory) {
            case INSUFFICIENT_FUNDS -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.INSUFFICIENT_FUNDS)
                    .retryable(true)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.RETRY)
                    .sanitizedCustomerMessage("Payment could not be completed due to insufficient funds. An automatic retry is scheduled.")
                    .diagnosticReason(rawReason != null ? rawReason : "Insufficient funds")
                    .timestamp(now)
                    .build();
            case EXPIRED_PAYMENT_METHOD -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PAYMENT_METHOD_EXPIRED)
                    .retryable(false)
                    .customerActionRequired(true)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.UPDATE_PAYMENT_METHOD)
                    .sanitizedCustomerMessage("The payment method on file has expired. Please update your payment details.")
                    .diagnosticReason(rawReason != null ? rawReason : "Expired card or token")
                    .timestamp(now)
                    .build();
            case MANDATE_INVALID, CONSENT_REVOKED -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PAYMENT_METHOD_REVOKED)
                    .retryable(false)
                    .customerActionRequired(true)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.UPDATE_PAYMENT_METHOD)
                    .sanitizedCustomerMessage("Recurring payment authorization is no longer valid. Please re-authorize or update your payment method.")
                    .diagnosticReason(rawReason != null ? rawReason : "Mandate invalid or consent revoked")
                    .timestamp(now)
                    .build();
            case PAYMENT_REQUIRED -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.CUSTOMER_ACTION_REQUIRED)
                    .retryable(false)
                    .customerActionRequired(true)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.UPDATE_PAYMENT_METHOD)
                    .sanitizedCustomerMessage("A valid payment method is required to renew this subscription.")
                    .diagnosticReason(rawReason != null ? rawReason : "Payment required")
                    .timestamp(now)
                    .build();
            case PROVIDER_TIMEOUT, NETWORK_ERROR -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.UNKNOWN_PAYMENT_OUTCOME)
                    .retryable(false)
                    .customerActionRequired(false)
                    .unknownOutcome(true)
                    .nextPermittedAction(NextPermittedAction.RECONCILE)
                    .sanitizedCustomerMessage("Payment confirmation is pending with your bank. Our systems are reconciling the transaction.")
                    .diagnosticReason(rawReason != null ? rawReason : "Provider timeout or network error")
                    .timestamp(now)
                    .build();
            case UNVERIFIED_PAYMENT, AMOUNT_MISMATCH -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PAYMENT_VERIFICATION_FAILED)
                    .retryable(false)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.NONE)
                    .sanitizedCustomerMessage("Payment verification could not be validated.")
                    .diagnosticReason(rawReason != null ? rawReason : "Payment verification or amount mismatch failure")
                    .timestamp(now)
                    .build();
            case INTERNAL_ERROR -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.INTERNAL_PROCESSING_FAILURE)
                    .retryable(true)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.RETRY)
                    .sanitizedCustomerMessage("A temporary processing error occurred. An automatic retry is scheduled.")
                    .diagnosticReason(rawReason != null ? rawReason : "Internal processing error")
                    .timestamp(now)
                    .build();
            case SUBSCRIPTION_NOT_ELIGIBLE -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.PERMANENTLY_UNRECOVERABLE)
                    .retryable(false)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.NONE)
                    .sanitizedCustomerMessage("Subscription is not eligible for automated recovery.")
                    .diagnosticReason(rawReason != null ? rawReason : "Subscription not eligible")
                    .timestamp(now)
                    .build();
            case PROVIDER_DECLINED -> PaymentFailureClassification.builder()
                    .category(PaymentFailureCategory.CONFIRMED_PAYMENT_DECLINED)
                    .retryable(true)
                    .customerActionRequired(false)
                    .unknownOutcome(false)
                    .nextPermittedAction(NextPermittedAction.RETRY)
                    .sanitizedCustomerMessage("Payment was declined by your bank. An automatic retry will be attempted.")
                    .diagnosticReason(rawReason != null ? rawReason : "Provider declined charge")
                    .timestamp(now)
                    .build();
        };
    }

    // Helper pattern matchers
    private boolean isNetworkOrTimeout(String code, String message, Throwable ex) {
        if (ex != null) {
            String exName = ex.getClass().getSimpleName().toLowerCase();
            if (exName.contains("timeout") || exName.contains("connect") || exName.contains("socket")) {
                return true;
            }
        }
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("timeout") || combined.contains("timed out") ||
               combined.contains("network") || combined.contains("gateway_timeout") ||
               combined.contains("504") || combined.contains("502");
    }

    private boolean isCustomerActionRequired(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("requires_action") || combined.contains("authentication_required") ||
               combined.contains("otp") || combined.contains("3ds") || combined.contains("action_required");
    }

    private boolean isPaymentMethodExpired(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("expired") || combined.contains("card_expired");
    }

    private boolean isMandateRevoked(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("revoked") || combined.contains("mandate_inactive") ||
               combined.contains("consent_revoked") || combined.contains("cancelled_by_user");
    }

    private boolean isInsufficientFunds(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("insufficient") || combined.contains("low_balance") || combined.contains("funds");
    }

    private boolean isRateLimited(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("rate_limit") || combined.contains("too_many_requests") || combined.contains("429");
    }

    private boolean isProviderTemporaryFailure(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("service_unavailable") || combined.contains("internal_server_error") ||
               combined.contains("500") || combined.contains("503");
    }

    private boolean isVerificationFailed(String code, String message) {
        String combined = ((code != null ? code : "") + " " + (message != null ? message : "")).toLowerCase();
        return combined.contains("verification") || combined.contains("signature_mismatch") ||
               combined.contains("unverified");
    }
}
