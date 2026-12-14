package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import java.util.Optional;

/** Persists account security state inside users.security_profile. */
public interface UserSecurityProfileRepository {
    Optional<UserSecurityProfileEntity> findByUserId(Long userId);
    Optional<UserSecurityProfileEntity> findByUserIdForUpdate(Long userId);
    UserSecurityProfileEntity save(UserSecurityProfileEntity profile);
}

