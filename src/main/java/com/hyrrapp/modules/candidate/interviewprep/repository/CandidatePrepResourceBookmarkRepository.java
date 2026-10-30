package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.CandidatePrepResourceBookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidatePrepResourceBookmarkRepository extends JpaRepository<CandidatePrepResourceBookmark, Long> {

    List<CandidatePrepResourceBookmark> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    Optional<CandidatePrepResourceBookmark> findByCandidateUserIdAndResourceId(Long candidateUserId, Long resourceId);

    boolean existsByCandidateUserIdAndResourceId(Long candidateUserId, Long resourceId);

    void deleteByCandidateUserIdAndResourceId(Long candidateUserId, Long resourceId);

    @Query("SELECT b.resource.id FROM CandidatePrepResourceBookmark b WHERE b.candidateUser.id = :userId")
    List<Long> findBookmarkedResourceIds(@Param("userId") Long userId);
}

