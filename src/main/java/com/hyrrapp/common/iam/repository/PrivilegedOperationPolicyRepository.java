package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.PrivilegedOperationPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PrivilegedOperationPolicyRepository extends JpaRepository<PrivilegedOperationPolicyEntity, String> {
    Optional<PrivilegedOperationPolicyEntity> findByOperationCode(String operationCode);
}

