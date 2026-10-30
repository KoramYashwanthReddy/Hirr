package com.hyrrapp.modules.evaluation.repository;

import com.hyrrapp.modules.evaluation.entity.Scorecard;
import com.hyrrapp.modules.evaluation.entity.ScorecardStatus;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScorecardRepository extends JpaRepository<Scorecard, Long> {

    List<Scorecard> findByCompanyId(Long companyId);

    List<Scorecard> findByCompanyIdAndStatus(Long companyId, ScorecardStatus status);

    Optional<Scorecard> findByCompanyIdAndTitleAndVersion(Long companyId, String title, Integer version);

    List<Scorecard> findByCompanyIdAndRoundType(Long companyId, InterviewRoundType roundType);

    List<Scorecard> findByCompanyIdAndJobId(Long companyId, Long jobId);

    Optional<Scorecard> findFirstByCompanyIdAndJobIdAndRoundTypeAndStatusOrderByVersionDesc(Long companyId, Long jobId, InterviewRoundType roundType, ScorecardStatus status);

    @Query("SELECT s FROM Scorecard s WHERE (s.companyId = :companyId OR s.companyId IS NULL) AND s.roundType = :roundType AND s.status = :status ORDER BY s.companyId NULLS LAST, s.version DESC")
    List<Scorecard> findApplicableScorecards(@Param("companyId") Long companyId,
                                            @Param("roundType") InterviewRoundType roundType,
                                            @Param("status") ScorecardStatus status);

    Optional<Scorecard> findFirstByCompanyIdAndRoundTypeAndStatusOrderByVersionDesc(Long companyId, InterviewRoundType roundType, ScorecardStatus status);

    Optional<Scorecard> findFirstByRoundTypeAndStatusAndCompanyIdIsNullOrderByVersionDesc(InterviewRoundType roundType, ScorecardStatus status);

    boolean existsByCompanyIdAndTitleAndVersion(Long companyId, String title, Integer version);
}

