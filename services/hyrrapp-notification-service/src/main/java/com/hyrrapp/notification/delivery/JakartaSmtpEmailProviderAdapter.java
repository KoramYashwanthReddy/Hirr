package com.hyrrapp.notification.delivery;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Module 21: Concrete Jakarta Mail / SMTP Provider Adapter with strict TLS enforcement,
 * truthful sandbox vs. provider-accepted distinction, and deterministic error classification.
 */
@Slf4j
@Primary
@Component
@RequiredArgsConstructor
public class JakartaSmtpEmailProviderAdapter implements EmailDeliveryProviderAdapter {

    private static final Pattern SECRET_REDACTION_PATTERN = Pattern.compile(
            "(?i)(password|secret|apikey|api_key|authorization|bearer)\\s*[:=]\\s*[^\\s,;\"']+"
    );

    private final NotificationEmailProperties emailProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Override
    public String getProviderId() {
        return "JAKARTA_SMTP";
    }

    @Override
    public ProviderSubmissionResponse submit(ProviderSubmissionCommand command) {
        long startNanos = System.nanoTime();

        // 1. Fail-closed TLS check when running in PRODUCTION mode
        if ("PRODUCTION".equalsIgnoreCase(emailProperties.getEnvironmentMode())
                && (!emailProperties.isRequireTls() || !emailProperties.isVerifyServerCertificate())) {
            long elapsedMs = elapsedMillis(startNanos);
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.TLS_CONFIGURATION_UNSAFE)
                    .sanitizedDiagnosticMessage("TLS and server certificate verification cannot be disabled in PRODUCTION mode")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 2. When live SMTP is disabled, record truthful SIMULATED_SANDBOX state (never claim real provider acceptance)
        if (!emailProperties.isEnabled()) {
            long elapsedMs = elapsedMillis(startNanos);
            String sandboxId = "sandbox-capture-" + UUID.randomUUID();
            log.info("Email processed in local sandbox capture mode [sandboxId={}, template={}, corrId={}]",
                    sandboxId, command.getTemplateId(), command.getCorrelationId());
            return ProviderSubmissionResponse.builder()
                    .providerId("LOCAL_SANDBOX_CAPTURE")
                    .providerMessageId(sandboxId)
                    .submissionState(EmailSubmissionState.SIMULATED_SANDBOX)
                    .errorCode(EmailDeliveryErrorCode.NONE)
                    .sanitizedDiagnosticMessage("Processed in local sandbox capture mode (hyrrapp.email.enabled=false); no external provider contacted")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 3. Verify JavaMailSender availability
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            long elapsedMs = elapsedMillis(startNanos);
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS)
                    .sanitizedDiagnosticMessage("JavaMailSender bean is unavailable when hyrrapp.email.enabled=true")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            helper.setFrom(new InternetAddress(command.getFromAddress(), command.getFromName(), "UTF-8"));
            if (StringUtils.hasText(command.getReplyToAddress())) {
                helper.setReplyTo(new InternetAddress(command.getReplyToAddress()));
            }
            helper.setTo(command.getRecipientEmail());
            helper.setSubject(command.getSubject());
            helper.setText(command.getPlainTextBody(), command.getHtmlBody());

            if (StringUtils.hasText(command.getCorrelationId())) {
                mimeMessage.setHeader("X-HirrApp-Correlation-ID", sanitizeHeaderValue(command.getCorrelationId()));
            }
            if (StringUtils.hasText(command.getTemplateId())) {
                mimeMessage.setHeader("X-HirrApp-Template-ID", sanitizeHeaderValue(command.getTemplateId()));
            }
            if (command.getSafeHeaders() != null) {
                for (Map.Entry<String, String> entry : command.getSafeHeaders().entrySet()) {
                    if (StringUtils.hasText(entry.getKey()) && StringUtils.hasText(entry.getValue())) {
                        mimeMessage.setHeader(sanitizeHeaderValue(entry.getKey()), sanitizeHeaderValue(entry.getValue()));
                    }
                }
            }

            mailSender.send(mimeMessage);
            long elapsedMs = elapsedMillis(startNanos);

            String rawMessageId = mimeMessage.getMessageID();
            String normalizedMessageId = StringUtils.hasText(rawMessageId)
                    ? rawMessageId.replace("<", "").replace(">", "").trim()
                    : "smtp-accepted-" + UUID.randomUUID();

            log.info("SMTP provider accepted email submission [providerMessageId={}, corrId={}, latencyMs={}]",
                    normalizedMessageId, command.getCorrelationId(), elapsedMs);

            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .providerMessageId(normalizedMessageId)
                    .submissionState(EmailSubmissionState.ACCEPTED)
                    .errorCode(EmailDeliveryErrorCode.NONE)
                    .sanitizedDiagnosticMessage("Provider accepted submission (SMTP 250 OK); downstream inbox delivery pending")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        } catch (Exception ex) {
            return classifyProviderException(ex, elapsedMillis(startNanos));
        }
    }

    @Override
    public ProviderSubmissionResponse classifyProviderException(Throwable exception, long elapsedMs) {
        String combined = buildCombinedExceptionText(exception);
        String lower = combined.toLowerCase(Locale.ROOT);

        // 1. Authentication failure (535 / MailAuthenticationException)
        if (exception instanceof MailAuthenticationException
                || lower.contains("535")
                || lower.contains("authentication failed")
                || lower.contains("invalid credentials")) {
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS)
                    .sanitizedDiagnosticMessage("Provider authentication failed (535 / invalid credentials)")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 2. TLS / Certificate verification failure
        if (hasCause(exception, SSLHandshakeException.class)
                || hasCause(exception, SSLException.class)
                || lower.contains("pkix path")
                || lower.contains("certificate")
                || lower.contains("starttls required")
                || lower.contains("tls handshake")) {
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.TLS_VERIFICATION_FAILURE)
                    .sanitizedDiagnosticMessage("TLS handshake or server certificate verification failed")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 3. Connection timeout BEFORE payload transmission -> safely retryable
        if (hasCause(exception, ConnectException.class)
                || lower.contains("connect timed out")
                || lower.contains("connection refused")
                || lower.contains("couldn't connect to host")) {
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND)
                    .sanitizedDiagnosticMessage("Pre-transmission connection timeout or refused connection")
                    .safelyRetryable(true)
                    .retryAfterSeconds(15)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 4. Read/socket timeout AFTER data transmission started -> UNKNOWN_OUTCOME (do NOT blindly retry)
        if (hasCause(exception, SocketTimeoutException.class)
                || lower.contains("read timed out")
                || lower.contains("timeout waiting for response after data")) {
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.UNKNOWN_OUTCOME)
                    .errorCode(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS)
                    .sanitizedDiagnosticMessage("Read timeout occurred after message submission began; provider acceptance is uncertain")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 5. Rate limit / throttling (421 / 454 / 429)
        if (lower.contains("421")
                || lower.contains("429")
                || lower.contains("rate limit")
                || lower.contains("too many connections")
                || lower.contains("throttled")) {
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.PROVIDER_RATE_LIMITED)
                    .sanitizedDiagnosticMessage("Provider rate limit or connection throttle encountered")
                    .safelyRetryable(true)
                    .retryAfterSeconds(60)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 6. Temporary 4xx provider outage (450 / 451 / 452)
        if (lower.contains("450") || lower.contains("451") || lower.contains("452") || lower.contains("temporary failure")) {
            return ProviderSubmissionResponse.builder()
                    .providerId(emailProperties.getProviderId())
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE)
                    .sanitizedDiagnosticMessage("Temporary 4xx provider error; eligible for bounded backoff retry")
                    .safelyRetryable(true)
                    .retryAfterSeconds(30)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 7. Permanent 5xx rejection (550 / 553 / 554 / MailParseException)
        return ProviderSubmissionResponse.builder()
                .providerId(emailProperties.getProviderId())
                .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                .errorCode(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION)
                .sanitizedDiagnosticMessage("Permanent provider rejection: " + redactSecrets(exception != null ? exception.getMessage() : "5xx error"))
                .safelyRetryable(false)
                .latencyMs(elapsedMs)
                .build();
    }

    @Override
    public Map<String, Object> getProviderCapabilitiesAndReadiness() {
        Map<String, Object> map = new LinkedHashMap<>();
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        map.put("providerId", emailProperties.isEnabled() ? emailProperties.getProviderId() : "LOCAL_SANDBOX_CAPTURE");
        map.put("liveDispatchEnabled", emailProperties.isEnabled());
        map.put("environmentMode", emailProperties.getEnvironmentMode());
        map.put("mailSenderBeanPresent", sender != null);
        map.put("tlsRequired", emailProperties.isRequireTls());
        map.put("verifyServerCertificate", emailProperties.isVerifyServerCertificate());
        map.put("connectionTimeoutMs", emailProperties.getConnectionTimeoutMs());
        map.put("readTimeoutMs", emailProperties.getReadTimeoutMs());
        map.put("configuredSenderAddress", emailProperties.getFrom());
        map.put("configuredVerifiedDomain", emailProperties.getVerifiedDomain());
        map.put("operationalStatus", emailProperties.isEnabled()
                ? (sender != null ? "LIVE_PROVIDER_CONFIGURED" : "MISCONFIGURED_MISSING_MAIL_SENDER")
                : "SANDBOX_CAPTURE_ACTIVE");
        return map;
    }

    public String redactSecrets(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "Unknown provider error";
        }
        String clean = SECRET_REDACTION_PATTERN.matcher(raw).replaceAll("$1=[REDACTED]");
        clean = clean.replaceAll("[\\r\\n]+", " ").trim();
        return clean.length() > 240 ? clean.substring(0, 237) + "..." : clean;
    }

    private String sanitizeHeaderValue(String val) {
        if (val == null) return "";
        return val.replaceAll("[\\r\\n\\u0000-\\u001F\\u007F]", "").trim();
    }

    private String buildCombinedExceptionText(Throwable ex) {
        if (ex == null) return "";
        StringBuilder sb = new StringBuilder();
        Throwable cur = ex;
        int depth = 0;
        while (cur != null && depth < 5) {
            if (cur.getMessage() != null) {
                sb.append(cur.getMessage()).append(' ');
            }
            cur = cur.getCause();
            depth++;
        }
        return sb.toString();
    }

    private boolean hasCause(Throwable ex, Class<? extends Throwable> target) {
        Throwable cur = ex;
        int depth = 0;
        while (cur != null && depth < 6) {
            if (target.isInstance(cur)) {
                return true;
            }
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    @Override
    public com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities getCapabilities() {
        return com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities.builder()
                .htmlSupported(true)
                .plainTextSupported(true)
                .customHeadersSupported(true)
                .attachmentsSupported(false)
                .idempotencySupported(false)
                .deliveryStatusWebhooksSupported(false)
                .bouncesAndComplaintsSupported(false)
                .providerSchedulingSupported(false)
                .rateLimitPerMinute(emailProperties.getProviderRateLimitPerMinute())
                .build();
    }

    @Override
    public com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult checkHealthAndDiagnostics() {
        boolean healthy = true;
        String status = "HEALTHY";
        Map<String, Object> details = new LinkedHashMap<>();

        details.put("providerId", getProviderId());
        details.put("enabled", emailProperties.isEnabled());
        details.put("environmentMode", emailProperties.getEnvironmentMode());
        details.put("tlsRequired", emailProperties.isRequireTls());
        details.put("verifyServerCertificate", emailProperties.isVerifyServerCertificate());
        details.put("connectionTimeoutMs", emailProperties.getConnectionTimeoutMs());
        details.put("readTimeoutMs", emailProperties.getReadTimeoutMs());

        if ("PRODUCTION".equalsIgnoreCase(emailProperties.getEnvironmentMode())
                && (!emailProperties.isRequireTls() || !emailProperties.isVerifyServerCertificate())) {
            healthy = false;
            status = "DEGRADED_UNSAFE_TLS";
            details.put("error", "TLS and certificate verification must be enabled in production");
        } else if (emailProperties.isEnabled() && mailSenderProvider.getIfAvailable() == null) {
            healthy = false;
            status = "UNCONFIGURED_MAIL_SENDER";
            details.put("error", "JavaMailSender bean is not available in application context");
        }

        return com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult.builder()
                .providerId(getProviderId())
                .healthy(healthy)
                .status(status)
                .checkedAt(java.time.Instant.now())
                .details(details)
                .build();
    }

    private long elapsedMillis(long startNanos) {
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }
}

