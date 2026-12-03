package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserSecurityProfileRepository extends JpaRepository<UserSecurityProfileEntity, Long> {
    Optional<UserSecurityProfileEntity> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from UserSecurityProfileEntity p where p.userId = :userId")
    Optional<UserSecurityProfileEntity> findByUserIdForUpdate(@Param("userId") Long userId);
}

