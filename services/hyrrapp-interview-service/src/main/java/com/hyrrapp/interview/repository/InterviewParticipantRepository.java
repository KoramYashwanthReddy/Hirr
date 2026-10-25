package com.hyrrapp.interview.repository;

import com.hyrrapp.interview.entity.InterviewParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewParticipantRepository extends JpaRepository<InterviewParticipant, Long> {

    List<InterviewParticipant> findByInterviewId(Long interviewId);

    Optional<InterviewParticipant> findByInterviewIdAndUserId(Long interviewId, Long userId);

    List<InterviewParticipant> findByUserId(Long userId);

    boolean existsByInterviewIdAndUserId(Long interviewId, Long userId);

    @Modifying
    @Query("DELETE FROM InterviewParticipant p WHERE p.interview.id = :interviewId AND p.userId = :userId")
    void deleteByInterviewIdAndUserId(@Param("interviewId") Long interviewId, @Param("userId") Long userId);
}
