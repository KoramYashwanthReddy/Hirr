package com.hyrrapp.config;

import com.hyrrapp.modules.superadmin.service.ApiIntegrationsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(15)
@RequiredArgsConstructor
@Slf4j
public class ApiIntegrationsInitializer implements CommandLineRunner {

    private final ApiIntegrationsService apiIntegrationsService;

    @Override
    public void run(String... args) {
        try {
            // Ensure system integration configuration cards exist
            apiIntegrationsService.getIntegrationsOverview();
        } catch (Exception e) {
            log.error("Failed to initialize API Integrations configuration", e);
        }
    }
}
