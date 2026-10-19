package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_participants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cal_parts_event_email", columnNames = {"event_id", "email"})
        },
        indexes = {
                @Index(name = "idx_cal_parts_event_id", columnList = "event_id"),
                @Index(name = "idx_cal_parts_user_id", columnList = "user_id"),
                @Index(name = "idx_cal_parts_email", columnList = "email"),
                @Index(name = "idx_cal_parts_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private CalendarEvent event;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "name", length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    @Builder.Default
    private CalendarParticipantRole role = CalendarParticipantRole.ATTENDEE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CalendarParticipantStatus status = CalendarParticipantStatus.NEEDS_ACTION;

    @Column(name = "invited_at", nullable = false)
    private LocalDateTime invitedAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.invitedAt == null) {
            this.invitedAt = now;
        }
        if (this.status == null) {
            this.status = CalendarParticipantStatus.NEEDS_ACTION;
        }
        if (this.role == null) {
            this.role = CalendarParticipantRole.ATTENDEE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
