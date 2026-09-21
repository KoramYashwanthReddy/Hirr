package com.hyrrapp.modules.communications.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "notification_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Builder.Default
    private Boolean newApplicationAlerts = true;

    @Builder.Default
    private Boolean interviewScheduleAlerts = true;

    @Builder.Default
    private Boolean scorecardReminders = true;

    @Builder.Default
    private Boolean securityAnomalyAlerts = true;

    private String digestFrequency;
    private String senderAddress;

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
