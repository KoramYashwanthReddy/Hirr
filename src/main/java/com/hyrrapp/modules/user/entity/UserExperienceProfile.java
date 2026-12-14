package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserExperienceProfile {

    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    private ExperienceLevel experienceLevel;

    private String currentJobTitle;

    private String currentCompany;

    private BigDecimal yearsOfExperience;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
