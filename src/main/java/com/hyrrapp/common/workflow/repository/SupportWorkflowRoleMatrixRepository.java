package com.hyrrapp.common.workflow.repository;

import com.hyrrapp.common.workflow.entity.SupportWorkflowRoleMatrixEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWorkflowRoleMatrixRepository extends JpaRepository<SupportWorkflowRoleMatrixEntity, Long> {

    Optional<SupportWorkflowRoleMatrixEntity> findByRoleName(String roleName);

    List<SupportWorkflowRoleMatrixEntity> findByCategory(String category);

    boolean existsByRoleName(String roleName);
}

