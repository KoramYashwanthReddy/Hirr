package com.hyrrapp.modules.candidate.passport.repository;

import com.hyrrapp.modules.candidate.passport.entity.CandidateCoverLetter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateCoverLetterRepository extends JpaRepository<CandidateCoverLetter, Long> {

    List<CandidateCoverLetter> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<CandidateCoverLetter> findByUserIdAndIsDefaultTrue(Long userId);

    Optional<CandidateCoverLetter> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE CandidateCoverLetter c SET c.isDefault = false WHERE c.userId = :userId")
    void clearDefaultCoverLetters(@Param("userId") Long userId);
}
