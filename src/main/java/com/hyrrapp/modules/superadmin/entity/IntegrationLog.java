package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "integration_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "integration_key")
    private String integrationKey; // GOOGLE_OAUTH, SMTP, DATABASE, REST_API, WEBHOOK

    @Column(name = "event_title", nullable = false)
    private String eventTitle; // e.g. "Google OAuth login successful"

    @Column(name = "detail")
    private String detail; // e.g. "user@gmail.com"

    @Column(name = "status", nullable = false)
    private String status; // SUCCESS, INFO, WARNING, FAILED

    @Column(name = "dot_color", nullable = false)
    private String dotColor; // green, blue, orange, red

    @Column(name = "timestamp_str")
    private String timestampStr; // e.g. "10:42 PM"

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
