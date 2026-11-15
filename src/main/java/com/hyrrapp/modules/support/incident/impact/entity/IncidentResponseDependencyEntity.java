package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_response_dependencies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ird_dep", columnNames = {"request_id", "depends_on_request_id"})
        },
        indexes = {
                @Index(name = "idx_ird_request_id", columnList = "request_id"),
                @Index(name = "idx_ird_depends_on", columnList = "depends_on_request_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentResponseDependencyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "depends_on_request_id", nullable = false)
    private Long dependsOnRequestId;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

