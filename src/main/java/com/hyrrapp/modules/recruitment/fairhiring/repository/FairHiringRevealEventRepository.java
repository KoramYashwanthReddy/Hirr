package com.hyrrapp.modules.recruitment.fairhiring.repository;

import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringRevealEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FairHiringRevealEventRepository extends JpaRepository<FairHiringRevealEvent, Long> {

    Optional<FairHiringRevealEvent> findFirstByApplicationIdOrderByRevealedAtDesc(Long applicationId);

    List<FairHiringRevealEvent> findByApplicationIdOrderByRevealedAtDesc(Long applicationId);

    boolean existsByApplicationId(Long applicationId);
}
