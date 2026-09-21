package com.hyrrapp.modules.communications.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "communication_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommunicationMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sender;
    private String avatar;
    private String avatarBg;
    private String title;
    private String snippet;

    @Column(columnDefinition = "TEXT")
    private String bodyHtml;

    private String type;       // announcement, notification, update, request, security, reminder
    private String typeLabel;  // Announcement, Notification, Update, Request, Security, Reminder
    private String typeClass;  // purple, blue, green, orange, red, cyan
    private String priority;   // Normal, High, Urgent
    private String attachmentName;
    private String time;       // human readable, e.g., "Just now", "2 hours ago"
    private String dateMeta;
    private String senderMeta;

    @Builder.Default
    private String status = "Unread";

    @Builder.Default
    private Boolean unread = true;

    private String email;

    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
