package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserSecurityProfileRepository extends JpaRepository<UserSecurityProfileEntity, Long> {
    Optional<UserSecurityProfileEntity> findByUserId(Long userId);
}

