package com.hyrrapp.template.health;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class TemplateServiceHealthIndicator implements HealthIndicator {

    @Override
    public Health health() {
        return Health.up()
                .withDetails(Map.of(
                        "service", "hyrrapp-template-service",
                        "status", "OPERATIONAL",
                        "runtime", "Java 21 LTS"
                ))
                .build();
    }
}
