package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "app_automation_event_dedup")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationEventDedupEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dedup_key", nullable = false, unique = true, length = 255)
    private String dedupKey;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "event_id", nullable = false, length = 128)
    private String eventId;

    @Column(name = "trigger_type", nullable = false, length = 64)
    private String triggerType;

    @Column(name = "target_entity_reference", nullable = false, length = 128)
    private String targetEntityReference;

    @Column(name = "company_id", nullable = false, length = 64)
    private String companyId;

    @Column(name = "execution_id", nullable = false, length = 64)
    private String executionId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

