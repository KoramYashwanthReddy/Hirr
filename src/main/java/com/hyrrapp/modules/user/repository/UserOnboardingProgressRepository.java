package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserOnboardingProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserOnboardingProgressRepository extends JpaRepository<UserOnboardingProgress, Long> {
    Optional<UserOnboardingProgress> findByUserId(Long userId);
    boolean existsByUserId(Long userId);
    void deleteByUserId(Long userId);
}
