package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileEducation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProfileEducationRepository extends JpaRepository<ProfileEducation, Long> {
    List<ProfileEducation> findByUserIdOrderByStartYearDesc(Long userId);
    Optional<ProfileEducation> findByIdAndUserId(Long id, Long userId);
}
