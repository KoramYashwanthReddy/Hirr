package com.hyrrapp.interview.repository;

import com.hyrrapp.interview.entity.InterviewOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InterviewOutboxEventRepository extends JpaRepository<InterviewOutboxEvent, UUID> {

    List<InterviewOutboxEvent> findByPublishedFalseOrderByCreatedAtAsc();
}
