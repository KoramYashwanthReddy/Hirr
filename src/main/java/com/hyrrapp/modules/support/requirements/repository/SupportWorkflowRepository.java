package com.hyrrapp.modules.support.requirements.repository;

import com.hyrrapp.modules.support.requirements.entity.SupportWorkflowEntity;
import com.hyrrapp.modules.support.requirements.entity.WorkflowCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWorkflowRepository extends JpaRepository<SupportWorkflowEntity, Long> {

    Optional<SupportWorkflowEntity> findByWorkflowId(String workflowId);

    List<SupportWorkflowEntity> findByCategoryOrderByIdAsc(WorkflowCategory category);

    List<SupportWorkflowEntity> findAllByOrderByIdAsc();
}

