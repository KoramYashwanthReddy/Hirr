package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.security.CalendarWebhookSecurityService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping({"/api/calendar/webhooks", "/api/v1/calendar/webhooks"})
@RequiredArgsConstructor
@Slf4j
public class CalendarWebhookController {

    private final CalendarIntegrationService calendarIntegrationService;
    private final CalendarWebhookSecurityService webhookSecurityService;

    @PostMapping(value = "/{provider}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.ALL_VALUE})
    public ResponseEntity<String> handleWebhook(
            @PathVariable String provider,
            @RequestParam(required = false) String validationToken,
            @RequestBody(required = false) String payload,
            @RequestHeader Map<String, String> headers
    ) {
        CalendarProvider calendarProvider;
        try {
            calendarProvider = CalendarProvider.valueOf(provider.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            log.warn("Rejected webhook for unknown calendar provider: {}", provider);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Unknown provider: " + provider);
        }

        log.info("Received external calendar webhook for provider: {}", calendarProvider);

        // 1. Validate payload size
        if (!webhookSecurityService.validatePayloadSize(payload)) {
            log.warn("Rejected calendar webhook: payload exceeds maximum allowed size");
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body("Payload too large");
        }

        // 2. Microsoft Graph webhook handshake: echo back validationToken
        if (validationToken != null && !validationToken.isBlank()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(validationToken);
        }

        // 3. Verify webhook authenticity (signature / token / handshake)
        boolean verified = webhookSecurityService.verifyAuthenticity(calendarProvider, payload, headers, validationToken);
        if (!verified) {
            log.warn("Calendar webhook authenticity verification failed for provider: {}", calendarProvider);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid webhook authenticity or signature");
        }

        // 4. Replay protection & Idempotency check
        String deliveryId = webhookSecurityService.extractDeliveryId(calendarProvider, payload, headers);
        if (webhookSecurityService.isDuplicateDelivery(calendarProvider, deliveryId)) {
            log.info("Duplicate webhook delivery detected and safely ignored for ID: {}", deliveryId);
            return ResponseEntity.ok("ALREADY_PROCESSED");
        }

        // 5. Record delivery in durable ledger
        webhookSecurityService.recordDelivery(
                calendarProvider, deliveryId, "CALENDAR_SYNC", payload, true, "PROCESSED", null
        );

        // 6. Delegate to integration service for event sync / reconciliation
        calendarIntegrationService.handleInboundWebhook(calendarProvider, payload, headers);
        return ResponseEntity.ok("OK");
    }
}
