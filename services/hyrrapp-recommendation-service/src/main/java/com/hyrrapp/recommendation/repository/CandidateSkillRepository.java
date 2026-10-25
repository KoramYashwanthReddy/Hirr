package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.CandidateSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateSkillRepository extends JpaRepository<CandidateSkill, Long> {

    List<CandidateSkill> findByCandidateIdOrderByPrimaryDescSkillNameAsc(Long candidateId);

    Optional<CandidateSkill> findByIdAndCandidateId(Long id, Long candidateId);

    Optional<CandidateSkill> findByCandidateIdAndNormalizedName(Long candidateId, String normalizedName);

    boolean existsByCandidateIdAndNormalizedName(Long candidateId, String normalizedName);

    void deleteByIdAndCandidateId(Long id, Long candidateId);
}
