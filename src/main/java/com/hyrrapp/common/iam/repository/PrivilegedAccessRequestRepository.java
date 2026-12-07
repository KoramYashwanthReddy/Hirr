package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.PrivilegedAccessRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;

@Repository
public interface PrivilegedAccessRequestRepository extends JpaRepository<PrivilegedAccessRequestEntity, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PrivilegedAccessRequestEntity r where r.requestId = :requestId")
    java.util.Optional<PrivilegedAccessRequestEntity> findByIdForUpdate(@Param("requestId") String requestId);
    List<PrivilegedAccessRequestEntity> findByStatus(String status);
    List<PrivilegedAccessRequestEntity> findByRequesterId(Long requesterId);
    List<PrivilegedAccessRequestEntity> findByTargetUserId(Long targetUserId);
}

