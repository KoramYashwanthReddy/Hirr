package com.hyrrapp.modules.email.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class EmailDeliveryScheduler {

    private final EmailCommunicationService emailCommunicationService;

    @Scheduled(fixedDelayString = "${hyrrapp.mail.poll-interval-ms:30000}")
    public void deliverQueuedEmails() {
        try {
            int processed = emailCommunicationService.processQueuedEmails();
            if (processed > 0) {
                log.info("Email delivery cycle processed {} queued records", processed);
            }
        } catch (Exception ex) {
            log.error("Email delivery cycle failed; category={}", ex.getClass().getSimpleName());
        }
    }
}
