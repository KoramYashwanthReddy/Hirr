package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cx_repeat_contact_corrections")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepeatContactCorrectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repeat_id", referencedColumnName = "repeat_id", nullable = false)
    private RepeatContactEntity repeatContact;

    @Column(name = "original_status", nullable = false, length = 32)
    private String originalStatus;

    @Column(name = "new_status", nullable = false, length = 32)
    private String newStatus;

    @Column(name = "original_confidence", nullable = false, length = 32)
    private String originalConfidence;

    @Column(name = "new_confidence", nullable = false, length = 32)
    private String newConfidence;

    @Column(name = "correction_reason", nullable = false, columnDefinition = "TEXT")
    private String correctionReason;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_name", nullable = false, length = 128)
    private String actorName;

    @Column(name = "corrected_at", nullable = false)
    @Builder.Default
    private LocalDateTime correctedAt = LocalDateTime.now();
}

