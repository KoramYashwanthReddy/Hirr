package com.hyrrapp.modules.recruitment.talentpool.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "talent_pool_member_tags",
        indexes = {
                @Index(name = "idx_pool_member_tags_member", columnList = "pool_member_id"),
                @Index(name = "idx_pool_member_tags_company_tag", columnList = "company_id, tag_name")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TalentPoolMemberTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pool_member_id", nullable = false)
    @ToString.Exclude
    private TalentPoolMember member;

    @Column(name = "pool_member_id", insertable = false, updatable = false)
    private Long poolMemberId;

    public Long getPoolMemberId() {
        if (this.poolMemberId != null) return this.poolMemberId;
        return this.member != null ? this.member.getId() : null;
    }

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "tag_name", nullable = false, length = 60)
    private String tagName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.tagName != null) {
            this.tagName = this.tagName.trim().toLowerCase();
        }
    }
}

