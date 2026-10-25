package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileExperience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProfileExperienceRepository extends JpaRepository<ProfileExperience, Long> {
    List<ProfileExperience> findByUserIdOrderByStartYearDesc(Long userId);
    Optional<ProfileExperience> findByIdAndUserId(Long id, Long userId);
}
