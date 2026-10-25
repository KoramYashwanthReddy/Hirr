package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProfileSkillRepository extends JpaRepository<ProfileSkill, Long> {
    List<ProfileSkill> findByUserIdOrderByPrimaryDescSkillNameAsc(Long userId);
    Optional<ProfileSkill> findByIdAndUserId(Long id, Long userId);
    Optional<ProfileSkill> findByUserIdAndSkillNameIgnoreCase(Long userId, String skillName);
    boolean existsByUserIdAndSkillNameIgnoreCase(Long userId, String skillName);
}
