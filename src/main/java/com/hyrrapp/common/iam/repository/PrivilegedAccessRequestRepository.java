package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.PrivilegedAccessRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PrivilegedAccessRequestRepository extends JpaRepository<PrivilegedAccessRequestEntity, String> {
    List<PrivilegedAccessRequestEntity> findByStatus(String status);
    List<PrivilegedAccessRequestEntity> findByRequesterId(Long requesterId);
    List<PrivilegedAccessRequestEntity> findByTargetUserId(Long targetUserId);
}

