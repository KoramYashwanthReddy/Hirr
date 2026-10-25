package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileCertification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProfileCertificationRepository extends JpaRepository<ProfileCertification, Long> {
    List<ProfileCertification> findByUserIdOrderByIssueYearDesc(Long userId);
    Optional<ProfileCertification> findByIdAndUserId(Long id, Long userId);
}
