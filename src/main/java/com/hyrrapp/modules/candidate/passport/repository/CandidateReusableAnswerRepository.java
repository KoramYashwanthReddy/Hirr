package com.hyrrapp.modules.candidate.passport.repository;

import com.hyrrapp.modules.candidate.passport.entity.CandidateReusableAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateReusableAnswerRepository extends JpaRepository<CandidateReusableAnswer, Long> {

    List<CandidateReusableAnswer> findByUserIdOrderByCategoryAsc(Long userId);

    List<CandidateReusableAnswer> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<CandidateReusableAnswer> findByUserIdAndQuestionKey(Long userId, String questionKey);

    Optional<CandidateReusableAnswer> findByIdAndUserId(Long id, Long userId);

    void deleteByUserIdAndQuestionKey(Long userId, String questionKey);
}
