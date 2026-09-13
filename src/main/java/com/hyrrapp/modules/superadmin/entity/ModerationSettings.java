package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "moderation_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModerationSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Builder.Default
    private Boolean autoFlagSpam = true;

    @Builder.Default
    private Boolean toxicityAiScan = true;

    @Builder.Default
    private Integer autoSuspendThreshold = 5;

    @Builder.Default
    private Integer flagThreshold = 3;

    @Builder.Default
    private String notifyAdminEmail = "security@hyrrapp.com";

    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    @PreUpdate
    protected void onSave() {
        updatedAt = LocalDateTime.now();
    }
}
