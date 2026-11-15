package com.hyrrapp.common.accessibility.repository;

import com.hyrrapp.common.accessibility.entity.AccessibilityUserPreferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccessibilityUserPreferenceRepository extends JpaRepository<AccessibilityUserPreferenceEntity, Long> {
    Optional<AccessibilityUserPreferenceEntity> findByUsername(String username);
    Optional<AccessibilityUserPreferenceEntity> findByPreferenceId(String preferenceId);
    Optional<AccessibilityUserPreferenceEntity> findByUserId(Long userId);
}

