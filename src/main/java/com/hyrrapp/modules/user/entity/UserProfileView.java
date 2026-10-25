package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_profile_views")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "viewed_user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User viewedUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "viewer_user_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User viewerUser;

    @Column(name = "viewer_role", length = 50)
    private String viewerRole;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(name = "view_source", length = 50)
    @Builder.Default
    private String viewSource = "DIRECT_PROFILE";

    @Column(name = "viewed_at", nullable = false)
    private LocalDateTime viewedAt;

    @PrePersist
    protected void onCreate() {
        if (this.viewedAt == null) {
            this.viewedAt = LocalDateTime.now();
        }
        if (this.viewSource == null) {
            this.viewSource = "DIRECT_PROFILE";
        }
    }
}
