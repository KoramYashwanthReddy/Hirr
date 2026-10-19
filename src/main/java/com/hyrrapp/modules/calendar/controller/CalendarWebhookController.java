package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/calendar/webhooks")
@RequiredArgsConstructor
@Slf4j
public class CalendarWebhookController {

    private final CalendarIntegrationService calendarIntegrationService;

    @PostMapping(value = "/{provider}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.ALL_VALUE})
    public ResponseEntity<String> handleWebhook(
            @PathVariable CalendarProvider provider,
            @RequestParam(required = false) String validationToken,
            @RequestBody(required = false) String payload,
            @RequestHeader Map<String, String> headers
    ) {
        log.info("Received external calendar webhook for provider: {}", provider);

        // Microsoft Graph webhook handshake: echo back validationToken
        if (validationToken != null && !validationToken.isBlank()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(validationToken);
        }

        calendarIntegrationService.handleInboundWebhook(provider, payload, headers);
        return ResponseEntity.ok("OK");
    }
}
