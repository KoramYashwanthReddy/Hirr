package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Locale;

@RestController
@RequestMapping({"/api/calendar/webhooks", "/api/v1/calendar/webhooks"})
@RequiredArgsConstructor
@Slf4j
public class CalendarWebhookController {

    private final CalendarIntegrationService calendarIntegrationService;

    @PostMapping(value = "/{provider}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.ALL_VALUE})
    public ResponseEntity<String> handleWebhook(
            @PathVariable String provider,
            @RequestParam(required = false) String validationToken,
            @RequestBody(required = false) String payload,
            @RequestHeader Map<String, String> headers
    ) {
        CalendarProvider calendarProvider = CalendarProvider.valueOf(provider.toUpperCase(Locale.ROOT));
        log.info("Received external calendar webhook for provider: {}", calendarProvider);

        // Microsoft Graph webhook handshake: echo back validationToken
        if (validationToken != null && !validationToken.isBlank()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(validationToken);
        }

        calendarIntegrationService.handleInboundWebhook(calendarProvider, payload, headers);
        return ResponseEntity.ok("OK");
    }
}
