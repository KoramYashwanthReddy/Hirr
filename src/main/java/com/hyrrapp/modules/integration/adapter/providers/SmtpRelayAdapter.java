package com.hyrrapp.modules.integration.adapter.providers;

import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.dto.ConfigFieldSchemaDto;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.*;
import java.util.*;
import java.util.Properties;

@Slf4j
@Component
public class SmtpRelayAdapter extends AbstractIntegrationAdapter {

    public static final String PROVIDER_ID = "smtp-relay";

    public SmtpRelayAdapter() {
        super(buildMetadata());
    }

    private static AdapterMetadata buildMetadata() {
        List<ConfigFieldSchemaDto> fields = List.of(
                ConfigFieldSchemaDto.builder()
                        .key("smtpHost")
                        .label("SMTP Host")
                        .fieldType("TEXT")
                        .required(true)
                        .placeholder("smtp.mailgun.org")
                        .helpText("Hostname or FQDN of the outbound SMTP relay server")
                        .build(),
                ConfigFieldSchemaDto.builder()
                        .key("smtpPort")
                        .label("SMTP Port")
                        .fieldType("INTEGER")
                        .required(true)
                        .placeholder("587")
                        .helpText("Port number (typically 587 for STARTTLS, 465 for SSL, or 25)")
                        .build(),
                ConfigFieldSchemaDto.builder()
                        .key("fromEmail")
                        .label("Sender Email Address")
                        .fieldType("TEXT")
                        .required(true)
                        .placeholder("recruiting@mycompany.com")
                        .helpText("Default From address used for outbound messages")
                        .build(),
                ConfigFieldSchemaDto.builder()
                        .key("useTls")
                        .label("Require TLS/STARTTLS")
                        .fieldType("BOOLEAN")
                        .required(false)
                        .placeholder("true")
                        .helpText("Enable cryptographic TLS negotiation")
                        .build()
        );

        return AdapterMetadata.builder()
                .providerId(PROVIDER_ID)
                .name("Custom Enterprise SMTP Relay")
                .version("1.0.0")
                .category(IntegrationCategory.COMMUNICATIONS)
                .authType(IntegrationAuthType.BASIC_AUTH)
                .supportedCapabilities(Set.of(
                        IntegrationCapability.VIEW_CATALOG,
                        IntegrationCapability.CONNECT_ACCOUNT,
                        IntegrationCapability.TEST_CONNECTION,
                        IntegrationCapability.TOGGLE_STATUS,
                        IntegrationCapability.DISCONNECT,
                        IntegrationCapability.VIEW_DETAILS,
                        IntegrationCapability.CONFIGURE_INTEGRATION
                ))
                .supportedOperations(Set.of("SEND_NOTIFICATION", "TEST_CONNECTION"))
                .configFields(fields)
                .interactiveAuthRequired(false)
                .connectionValidationSupported(true)
                .healthCheckSupported(true)
                .build();
    }

    @Override
    protected void validateCustomConfiguration(Map<String, Object> configuration,
                                               List<String> errors,
                                               Map<String, String> fieldErrors) {
        String host = configuration.get("smtpHost") != null ? String.valueOf(configuration.get("smtpHost")).trim() : "";
        if (host.equalsIgnoreCase("localhost") || host.startsWith("127.") || host.equals("::1") || host.equals("169.254.169.254")) {
            String msg = "Host cannot be localhost or private loopback address";
            errors.add(msg);
            fieldErrors.put("smtpHost", msg);
        }

        Object portObj = configuration.get("smtpPort");
        if (portObj != null && !String.valueOf(portObj).isBlank()) {
            try {
                int port = Integer.parseInt(String.valueOf(portObj).trim());
                if (port < 1 || port > 65535) {
                    String msg = "Port must be between 1 and 65535";
                    errors.add(msg);
                    fieldErrors.put("smtpPort", msg);
                }
            } catch (NumberFormatException e) {
                String msg = "Port must be a valid integer";
                errors.add(msg);
                fieldErrors.put("smtpPort", msg);
            }
        }

        String email = configuration.get("fromEmail") != null ? String.valueOf(configuration.get("fromEmail")).trim() : "";
        if (!email.isBlank() && !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            String msg = "Sender email address is invalid";
            errors.add(msg);
            fieldErrors.put("fromEmail", msg);
        }
    }

    @Override
    public AdapterValidationResult validateConnection(AdapterExecutionContext context) {
        long start = System.currentTimeMillis();
        String host = context.getConfigString("smtpHost");
        String portStr = context.getConfigString("smtpPort");

        if (host == null || host.isBlank()) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.INVALID_CONFIGURATION,
                    "Missing smtpHost configuration", System.currentTimeMillis() - start);
        }

        int port = 587;
        try {
            if (portStr != null && !portStr.isBlank()) {
                port = Integer.parseInt(portStr);
            }
        } catch (NumberFormatException e) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.INVALID_CONFIGURATION,
                    "Invalid smtpPort: " + portStr, System.currentTimeMillis() - start);
        }

        // SSRF check on SMTP Host
        if (host.equalsIgnoreCase("localhost") || host.startsWith("127.") || host.equals("::1") || host.equals("169.254.169.254")) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.SSRF_BLOCKED,
                    "SSRF Blocked: Local and loopback hosts are not allowed", System.currentTimeMillis() - start);
        }

        // Live Socket Connectivity Probe
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 4000);
            socket.setSoTimeout(4000);

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
                String greeting = reader.readLine();
                long latency = System.currentTimeMillis() - start;
                if (greeting != null && greeting.startsWith("220")) {
                    return AdapterValidationResult.success(PROVIDER_ID,
                            String.format("Successfully connected to SMTP relay %s:%d (Banner: %s)", host, port, greeting.trim()), latency);
                } else {
                    return AdapterValidationResult.degraded(PROVIDER_ID,
                            String.format("Connected to %s:%d but received non-standard SMTP response: %s", host, port, greeting),
                            latency, Map.of("banner", String.valueOf(greeting)));
                }
            }
        } catch (SocketTimeoutException e) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.CONNECTION_TIMEOUT,
                    "Timeout connecting to SMTP server " + host + ":" + port, System.currentTimeMillis() - start);
        } catch (UnknownHostException e) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.PROVIDER_UNAVAILABLE,
                    "Cannot resolve SMTP server hostname: " + host, System.currentTimeMillis() - start);
        } catch (ConnectException e) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.PROVIDER_UNAVAILABLE,
                    "Connection refused by SMTP server " + host + ":" + port, System.currentTimeMillis() - start);
        } catch (Exception e) {
            AdapterException norm = normalizeError(e, "validateConnection");
            return AdapterValidationResult.failure(PROVIDER_ID, norm.getErrorCode(), norm.getMessage(), System.currentTimeMillis() - start);
        }
    }

    @Override
    public AdapterOperationResult executeOperation(String operation, AdapterExecutionContext context, Map<String, Object> parameters) {
        long start = System.currentTimeMillis();
        if ("TEST_CONNECTION".equalsIgnoreCase(operation)) {
            AdapterValidationResult vr = validateConnection(context);
            if (vr.isSuccessful()) {
                return AdapterOperationResult.success(operation, vr.getStatusMessage(), null, vr.getLatencyMs());
            } else {
                return AdapterOperationResult.failure(operation, vr.getErrorCode(), vr.getStatusMessage(), vr.getLatencyMs());
            }
        }

        if ("SEND_NOTIFICATION".equalsIgnoreCase(operation)) {
            String recipient = parameters != null ? stringParameter(parameters, "recipient") : null;
            if (recipient == null || recipient.isBlank() || !recipient.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                return AdapterOperationResult.failure(operation, AdapterErrorCode.INVALID_CONFIGURATION,
                        "A valid recipient email is required", System.currentTimeMillis() - start);
            }
            try {
                String host = context.getConfigString("smtpHost");
                String from = context.getConfigString("fromEmail");
                if (host == null || host.isBlank() || from == null || from.isBlank()) {
                    return AdapterOperationResult.failure(operation, AdapterErrorCode.INVALID_CONFIGURATION,
                            "SMTP host and sender email must be configured", System.currentTimeMillis() - start);
                }
                int port = Integer.parseInt(Optional.ofNullable(context.getConfigString("smtpPort")).orElse("587"));
                JavaMailSenderImpl sender = new JavaMailSenderImpl();
                sender.setHost(host);
                sender.setPort(port);
                sender.setUsername(context.getCredential("username"));
                sender.setPassword(context.getCredential("password"));
                Properties properties = sender.getJavaMailProperties();
                boolean tls = Boolean.parseBoolean(Optional.ofNullable(context.getConfigString("useTls")).orElse("true"));
                properties.put("mail.smtp.auth", String.valueOf(sender.getUsername() != null && !sender.getUsername().isBlank()));
                properties.put("mail.smtp.starttls.enable", String.valueOf(tls));
                properties.put("mail.smtp.starttls.required", String.valueOf(tls));
                properties.put("mail.smtp.connectiontimeout", "5000");
                properties.put("mail.smtp.timeout", "8000");

                var message = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
                helper.setFrom(from);
                helper.setTo(recipient);
                helper.setSubject(Optional.ofNullable(stringParameter(parameters, "subject")).orElse("HirrApp integration test"));
                helper.setText(Optional.ofNullable(stringParameter(parameters, "text"))
                        .orElse("This is a HirrApp integration delivery test."), false);
                sender.send(message);
                return AdapterOperationResult.success(operation, "SMTP relay accepted the test email",
                        Map.of("providerMessageId", Optional.ofNullable(message.getMessageID()).orElse("smtp-accepted")),
                        System.currentTimeMillis() - start);
            } catch (NumberFormatException ex) {
                return AdapterOperationResult.failure(operation, AdapterErrorCode.INVALID_CONFIGURATION,
                        "SMTP port is invalid", System.currentTimeMillis() - start);
            } catch (Exception ex) {
                AdapterException normalized = normalizeError(ex, "executeOperation:SEND_NOTIFICATION");
                return AdapterOperationResult.failure(operation, normalized.getErrorCode(), normalized.getMessage(),
                        System.currentTimeMillis() - start);
            }
        }

        throw new CapabilityNotSupportedException(PROVIDER_ID, operation);
    }

    private String stringParameter(Map<String, Object> parameters, String key) {
        Object value = parameters != null ? parameters.get(key) : null;
        return value == null ? null : String.valueOf(value).trim();
    }

    @Override
    public AdapterOperationResult disconnect(AdapterExecutionContext context, boolean revokeExternalAuthorization) {
        return AdapterOperationResult.success("DISCONNECT", "SMTP Relay configuration disabled and cleaned up", null, 5L);
    }
}
