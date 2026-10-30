package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.ApplicationCollaborationComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationCollaborationCommentRepository extends JpaRepository<ApplicationCollaborationComment, Long> {

    List<ApplicationCollaborationComment> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);

    List<ApplicationCollaborationComment> findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(Long companyId, Long applicationId);

    int countByApplicationId(Long applicationId);
}

