package com.hyrrapp.modules.preference.repository;

import com.hyrrapp.modules.preference.entity.UserPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserPreferenceRepository extends JpaRepository<UserPreference, Long> {
    Optional<UserPreference> findByUserId(Long userId);
    boolean existsByUserId(Long userId);
}
