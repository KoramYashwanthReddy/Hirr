package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileJobPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProfileJobPreferenceRepository extends JpaRepository<ProfileJobPreference, Long> {
    Optional<ProfileJobPreference> findByUserId(Long userId);
    boolean existsByUserId(Long userId);
}
