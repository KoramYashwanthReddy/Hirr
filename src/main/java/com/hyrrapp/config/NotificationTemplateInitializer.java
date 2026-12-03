package com.hyrrapp.config;

import com.hyrrapp.modules.support.notification.entity.NotificationTemplateEntity;
import com.hyrrapp.modules.support.notification.repository.NotificationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@Order(25)
@RequiredArgsConstructor
public class NotificationTemplateInitializer implements CommandLineRunner {

    private final NotificationTemplateRepository templateRepository;

    @Override
    public void run(String... args) {
        try {
            if (templateRepository.count() > 0) {
                log.info("NotificationTemplateInitializer: {} existing notification templates found in database.", templateRepository.count());
                return;
            }

            log.info("NotificationTemplateInitializer: Seeding baseline support notification templates into database...");

            List<NotificationTemplateEntity> initialTemplates = List.of(
                    NotificationTemplateEntity.builder()
                            .templateId("SNT-001")
                            .templateKey("NOTIF-TMPL-SECURITY-ALERT")
                            .name("Security Alert - Threat")
                            .category("SECURITY")
                            .channel("EMAIL")
                            .subjectTemplate("[ALERT] Incident Detected on {{node_id}}")
                            .titleTemplate("Security Alert")
                            .bodyTemplate("Security incident detected on node {{node_id}} for operator {{user_name}}. Please review the security audit ledger.")
                            .status("PUBLISHED")
                            .version(1)
                            .variableSchemaJson("[\"user_name\",\"node_id\"]")
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .createdBy("SYSTEM_INITIALIZER")
                            .updatedBy("SYSTEM_INITIALIZER")
                            .build(),
                    NotificationTemplateEntity.builder()
                            .templateId("SNT-002")
                            .templateKey("NOTIF-TMPL-KYB-APPROVED")
                            .name("Tenant KYB Approved")
                            .category("COMPLIANCE")
                            .channel("EMAIL")
                            .subjectTemplate("Company verification approved for {{company_name}}")
                            .titleTemplate("Tenant Verification Approved")
                            .bodyTemplate("The compliance verification for {{company_name}} has been approved. Tenant access is now active.")
                            .status("PUBLISHED")
                            .version(1)
                            .variableSchemaJson("[\"company_name\"]")
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .createdBy("SYSTEM_INITIALIZER")
                            .updatedBy("SYSTEM_INITIALIZER")
                            .build(),
                    NotificationTemplateEntity.builder()
                            .templateId("SNT-003")
                            .templateKey("NOTIF-TMPL-INVOICE-OVERDUE")
                            .name("Invoice Overdue Warning")
                            .category("BILLING")
                            .channel("EMAIL")
                            .subjectTemplate("Invoice Overdue Notice: ₹{{amount}}")
                            .titleTemplate("Invoice Overdue Notice")
                            .bodyTemplate("Invoice for ₹{{amount}} is past due as of {{due_date}}. Please complete payment to avoid service interruption.")
                            .status("PUBLISHED")
                            .version(1)
                            .variableSchemaJson("[\"amount\",\"due_date\"]")
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .createdBy("SYSTEM_INITIALIZER")
                            .updatedBy("SYSTEM_INITIALIZER")
                            .build(),
                    NotificationTemplateEntity.builder()
                            .templateId("SNT-004")
                            .templateKey("NOTIF-TMPL-MAINTENANCE-NOTICE")
                            .name("Maintenance Notice")
                            .category("OPERATIONS")
                            .channel("IN_APP")
                            .subjectTemplate("Scheduled Maintenance Notice")
                            .titleTemplate("Platform Maintenance")
                            .bodyTemplate("Platform maintenance begins at {{window_start}}. Worker queues will drain gracefully.")
                            .status("PUBLISHED")
                            .version(1)
                            .variableSchemaJson("[\"window_start\"]")
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .createdBy("SYSTEM_INITIALIZER")
                            .updatedBy("SYSTEM_INITIALIZER")
                            .build()
            );

            templateRepository.saveAll(initialTemplates);
            log.info("NotificationTemplateInitializer: Successfully seeded {} baseline templates into database.", initialTemplates.size());
        } catch (Exception ex) {
            log.warn("NotificationTemplateInitializer: Could not initialize notification templates: {}", ex.getMessage());
        }
    }
}
