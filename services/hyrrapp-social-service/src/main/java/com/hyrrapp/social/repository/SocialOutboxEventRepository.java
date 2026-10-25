package com.hyrrapp.social.repository;

import com.hyrrapp.social.entity.SocialOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SocialOutboxEventRepository extends JpaRepository<SocialOutboxEvent, UUID> {
    List<SocialOutboxEvent> findByPublishedFalseOrderByCreatedAtAsc();
}
