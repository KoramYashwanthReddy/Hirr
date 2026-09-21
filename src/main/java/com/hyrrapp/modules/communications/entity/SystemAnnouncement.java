package com.hyrrapp.modules.communications.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_announcements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemAnnouncement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String audience;
    private String type;
    private String title;

    @Column(columnDefinition = "TEXT")
    private String body;

    @Builder.Default
    private Boolean bannerChannel = true;

    @Builder.Default
    private Boolean emailChannel = true;

    @Builder.Default
    private Boolean pushChannel = false;

    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
