package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileProject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProfileProjectRepository extends JpaRepository<ProfileProject, Long> {
    List<ProfileProject> findByUserIdOrderByStartYearDesc(Long userId);
    Optional<ProfileProject> findByIdAndUserId(Long id, Long userId);
}
