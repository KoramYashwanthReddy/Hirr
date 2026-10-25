package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.ApplicationAssignmentHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationAssignmentHistoryRepository extends JpaRepository<ApplicationAssignmentHistory, Long> {

    List<ApplicationAssignmentHistory> findByApplicationIdOrderByAssignedAtDesc(Long applicationId);

    List<ApplicationAssignmentHistory> findByAssignedRecruiterIdOrderByAssignedAtDesc(Long recruiterId);
}
