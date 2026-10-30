package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.CandidateInterviewPrepTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateInterviewPrepTemplateRepository extends JpaRepository<CandidateInterviewPrepTemplate, Long> {

    List<CandidateInterviewPrepTemplate> findByIsSystemTemplateTrueOrderByCategoryAscTitleAsc();

    List<CandidateInterviewPrepTemplate> findByCreatedByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT t FROM CandidateInterviewPrepTemplate t WHERE t.isSystemTemplate = true OR t.createdByUser.id = :userId ORDER BY t.isSystemTemplate DESC, t.title ASC")
    List<CandidateInterviewPrepTemplate> findAllAvailableTemplates(@Param("userId") Long userId);

    Optional<CandidateInterviewPrepTemplate> findByIdAndCreatedByUserId(Long id, Long userId);
}

