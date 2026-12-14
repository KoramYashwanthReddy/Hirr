package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserCareerGoal {

    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    private String goal;

    private LocalDateTime createdAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
