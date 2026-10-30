package com.hyrrapp.modules.recruitment.talentpool.repository;

import com.hyrrapp.modules.recruitment.talentpool.entity.NoteVisibility;
import com.hyrrapp.modules.recruitment.talentpool.entity.RecruiterCandidateNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruiterCandidateNoteRepository extends JpaRepository<RecruiterCandidateNote, Long> {

    @Query("SELECT n FROM RecruiterCandidateNote n WHERE n.companyId = :companyId AND n.candidateUserId = :candidateUserId " +
           "AND (n.visibility = com.hyrrapp.modules.recruitment.talentpool.entity.NoteVisibility.TEAM " +
           "     OR n.authorUserId = :authorUserId) " +
           "ORDER BY n.createdAt DESC")
    List<RecruiterCandidateNote> findVisibleNotes(
            @Param("companyId") Long companyId,
            @Param("candidateUserId") Long candidateUserId,
            @Param("authorUserId") Long authorUserId
    );

    List<RecruiterCandidateNote> findByCompanyIdAndCandidateUserIdOrderByCreatedAtDesc(Long companyId, Long candidateUserId);
}

