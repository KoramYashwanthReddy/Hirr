package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_relationship_ownership_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RelationshipOwnershipHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "history_id", nullable = false, unique = true, length = 64)
    private String historyId;

    @Column(name = "relationship_id", nullable = false, length = 64)
    private String relationshipId;

    @Column(name = "previous_owner_id")
    private Long previousOwnerId;

    @Column(name = "previous_owner_name", length = 128)
    private String previousOwnerName;

    @Column(name = "new_owner_id", nullable = false)
    private Long newOwnerId;

    @Column(name = "new_owner_name", nullable = false, length = 128)
    private String newOwnerName;

    @Column(name = "reassigned_by_id", nullable = false)
    private Long reassignedById;

    @Column(name = "reassigned_by_name", nullable = false, length = 128)
    private String reassignedByName;

    @Column(name = "reassignment_reason", columnDefinition = "TEXT")
    private String reassignmentReason;

    @Column(name = "reassigned_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime reassignedAt = LocalDateTime.now();
}

