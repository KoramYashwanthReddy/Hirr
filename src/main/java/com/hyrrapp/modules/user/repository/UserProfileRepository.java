package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    Optional<UserProfile> findByUserId(Long userId);
    java.util.List<UserProfile> findByUserIdIn(java.util.Collection<Long> userIds);
    boolean existsByUserId(Long userId);
    void deleteByUserId(Long userId);
}
