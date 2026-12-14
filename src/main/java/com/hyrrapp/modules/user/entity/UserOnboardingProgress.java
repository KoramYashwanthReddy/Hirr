package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserOnboardingProgress {

    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Builder.Default
    private OnboardingStatus status = OnboardingStatus.NOT_STARTED;

    @Builder.Default
    private int currentStep = 1;

    @Builder.Default
    private String completedSteps = "";

    private LocalDateTime completedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public Set<String> getCompletedStepSet() {
        if (completedSteps == null || completedSteps.isBlank()) {
            return new HashSet<>();
        }
        return Arrays.stream(completedSteps.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    public void addCompletedStep(String step) {
        Set<String> set = getCompletedStepSet();
        set.add(step.trim().toUpperCase());
        this.completedSteps = String.join(",", set);
    }

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
