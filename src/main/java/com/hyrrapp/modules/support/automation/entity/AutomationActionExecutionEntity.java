package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "aut_action_executions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationActionExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", referencedColumnName = "execution_id", nullable = false)
    private AutomationExecutionEntity execution;

    @Column(name = "action_order", nullable = false)
    private int actionOrder;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "parameters_json", columnDefinition = "TEXT")
    private String parametersJson;

    @Column(name = "validation_outcome", nullable = false, length = 32)
    private String validationOutcome; // PASSED, FAILED

    @Column(name = "execution_outcome", nullable = false, length = 32)
    private String executionOutcome; // SUCCESS, FAILED, SKIPPED

    @Column(name = "result_summary", columnDefinition = "TEXT")
    private String resultSummary;

    @Column(name = "error_details", columnDefinition = "TEXT")
    private String errorDetails;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "completion_time")
    private LocalDateTime completionTime;
}

