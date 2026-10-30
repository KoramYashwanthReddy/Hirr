package com.hyrrapp.modules.recruitment.talentpool.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "talent_pool_members",
        indexes = {
                @Index(name = "idx_talent_pool_members_pool_status", columnList = "pool_id, status"),
                @Index(name = "idx_talent_pool_members_candidate", columnList = "candidate_user_id"),
                @Index(name = "idx_talent_pool_members_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TalentPoolMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pool_id", nullable = false)
    @ToString.Exclude
    private TalentPool pool;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private MemberStatus status = MemberStatus.ACTIVE;

    @Column(name = "inclusion_reason", length = 500)
    private String inclusionReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 50)
    @Builder.Default
    private MemberSource source = MemberSource.MANUAL;

    @Column(name = "added_by_user_id", nullable = false)
    private Long addedByUserId;

    @Column(name = "added_at", nullable = false, updatable = false)
    private LocalDateTime addedAt;

    @Column(name = "removed_at")
    private LocalDateTime removedAt;

    @Column(name = "removed_by_user_id")
    private Long removedByUserId;

    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TalentPoolMemberTag> tags = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.addedAt = LocalDateTime.now();
        if (this.status == null) this.status = MemberStatus.ACTIVE;
        if (this.source == null) this.source = MemberSource.MANUAL;
    }
}

