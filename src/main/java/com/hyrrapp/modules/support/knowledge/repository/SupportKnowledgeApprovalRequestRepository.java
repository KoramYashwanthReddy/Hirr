package com.hyrrapp.modules.support.knowledge.repository;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeApprovalRequestEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeApprovalRequestRepository extends JpaRepository<SupportKnowledgeApprovalRequestEntity, Long> {

    Optional<SupportKnowledgeApprovalRequestEntity> findByRequestId(String requestId);

    List<SupportKnowledgeApprovalRequestEntity> findByArticleIdOrderByCreatedAtDesc(String articleId);

    List<SupportKnowledgeApprovalRequestEntity> findByWorkflowState(String workflowState);

    Page<SupportKnowledgeApprovalRequestEntity> findByWorkflowState(String workflowState, Pageable pageable);

    boolean existsByArticleIdAndWorkflowState(String articleId, String workflowState);

    long countByWorkflowState(String workflowState);
}
