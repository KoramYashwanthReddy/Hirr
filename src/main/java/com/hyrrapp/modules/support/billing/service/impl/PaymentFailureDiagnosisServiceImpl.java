package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.support.billing.dto.PaymentFailureDiagnosisDto;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.PaymentFailureDiagnosisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentFailureDiagnosisServiceImpl implements PaymentFailureDiagnosisService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public PaymentFailureDiagnosisDto diagnoseFailure(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        String code = tx.getFailureCode() != null ? tx.getFailureCode() : "NONE";
        String reason = tx.getFailureReason() != null ? tx.getFailureReason() : "";

        String classification = inferClassification(code, reason, tx.getStatus());
        String stage = inferProcessingStage(code, reason, tx.getStatus());
        boolean retryEligible = isRetryEligible(classification, tx.getStatus());

        List<String> recommendations = buildRecommendations(classification, tx);

        String sanitizedResponse = tx.getRawResponseJson() != null
                ? secretSanitizer.sanitize(tx.getRawResponseJson()) : null;

        return PaymentFailureDiagnosisDto.builder()
                .transactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .status(tx.getStatus() != null ? tx.getStatus().name() : "PENDING")
                .failureCode(code)
                .failureReason(secretSanitizer.sanitize(reason))
                .failureClassification(classification)
                .processingStage(stage)
                .sanitizedProviderResponse(sanitizedResponse)
                .correlationId(tx.getIdempotencyKey())
                .retryEligible(retryEligible)
                .recommendations(recommendations)
                .diagnosedAt(LocalDateTime.now())
                .build();
    }

    private String inferClassification(String code, String reason, TransactionStatus status) {
        if (status == TransactionStatus.SUCCEEDED) {
            return "NONE";
        }
        String combined = (code + " " + reason).toLowerCase(Locale.ROOT);
        if (combined.contains("insufficient") || combined.contains("balance")) {
            return "INSUFFICIENT_FUNDS";
        }
        if (combined.contains("decline") || combined.contains("card") || combined.contains("rejected") || combined.contains("expired")) {
            return "PAYMENT_METHOD_REJECTED";
        }
        if (combined.contains("timeout") || combined.contains("timed_out") || combined.contains("timedout")) {
            return "NETWORK_TIMEOUT";
        }
        if (combined.contains("provider") || combined.contains("gateway") || combined.contains("503") || combined.contains("502")) {
            return "PROVIDER_UNAVAILABLE";
        }
        if (combined.contains("webhook") || combined.contains("signature")) {
            return "WEBHOOK_VERIFICATION_FAILURE";
        }
        if (combined.contains("auth") || combined.contains("unauthorized") || combined.contains("forbidden") || combined.contains("api_key")) {
            return "CONFIGURATION_AUTHENTICATION_FAILURE";
        }
        if (combined.contains("otp") || combined.contains("3ds") || combined.contains("action") || combined.contains("challenge")) {
            return "CUSTOMER_ACTION_REQUIRED";
        }
        if (combined.contains("invalid") || combined.contains("bad_request") || combined.contains("param")) {
            return "INVALID_PAYMENT_REQUEST";
        }
        if (status == TransactionStatus.FAILED) {
            return "INTERNAL_PROCESSING_FAILURE";
        }
        return "UNKNOWN_FAILURE";
    }

    private String inferProcessingStage(String code, String reason, TransactionStatus status) {
        String combined = (code + " " + reason).toLowerCase(Locale.ROOT);
        if (combined.contains("init") || combined.contains("create_order")) return "INITIATION";
        if (combined.contains("webhook")) return "WEBHOOK_DISPATCH";
        if (combined.contains("callback")) return "CALLBACK";
        if (combined.contains("capture")) return "CAPTURE";
        if (combined.contains("auth") || combined.contains("decline") || combined.contains("balance")) return "AUTHORIZATION";
        return status == TransactionStatus.SUCCEEDED ? "COMPLETED" : "PROCESSING";
    }

    private boolean isRetryEligible(String classification, TransactionStatus status) {
        if (status == TransactionStatus.SUCCEEDED) return false;
        return switch (classification) {
            case "NETWORK_TIMEOUT", "PROVIDER_UNAVAILABLE", "INSUFFICIENT_FUNDS", "CUSTOMER_ACTION_REQUIRED" -> true;
            default -> false;
        };
    }

    private List<String> buildRecommendations(String classification, PaymentTransactionEntity tx) {
        List<String> recs = new ArrayList<>();
        switch (classification) {
            case "PAYMENT_METHOD_REJECTED" -> {
                recs.add("Ask the customer to check card expiration, CVV, or update payment method details.");
                recs.add("Advise customer to contact their issuing bank to approve online merchant transactions.");
            }
            case "INSUFFICIENT_FUNDS" -> {
                recs.add("Request the customer to ensure sufficient funds or credit limit before re-attempting.");
                recs.add("Offer alternate payment instruments or split billing if supported.");
            }
            case "CUSTOMER_ACTION_REQUIRED" -> {
                recs.add("Verify whether the customer completed 3D-Secure or Two-Factor Authentication promptly.");
                recs.add("Instruct the customer to retry with active mobile OTP verification.");
            }
            case "NETWORK_TIMEOUT", "PROVIDER_UNAVAILABLE" -> {
                recs.add("Verify provider status page and gateway connectivity.");
                recs.add("Perform authoritative transaction status lookup to ensure no debit occurred before re-attempting.");
            }
            case "WEBHOOK_VERIFICATION_FAILURE" -> {
                recs.add("Inspect payment gateway webhook delivery logs and signing keys in admin console.");
                recs.add("Check if delayed confirmation was received under an alternate provider reference.");
            }
            default -> {
                recs.add("Review provider transaction reference (" +
                        (tx.getProviderPaymentId() != null ? tx.getProviderPaymentId() : "N/A") + ") in gateway console.");
                recs.add("Verify that invoice delivery or subscription activation was not delayed.");
            }
        }
        return recs;
    }
}

