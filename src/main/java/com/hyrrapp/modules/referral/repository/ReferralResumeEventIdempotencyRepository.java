package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralResumeEventIdempotencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralResumeEventIdempotencyRepository extends JpaRepository<ReferralResumeEventIdempotencyEntity, Long> {

    Optional<ReferralResumeEventIdempotencyEntity> findByEventId(String eventId);

    boolean existsByEventId(String eventId);
}

