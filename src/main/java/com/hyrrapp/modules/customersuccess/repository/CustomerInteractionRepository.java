package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.CustomerInteractionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerInteractionRepository extends JpaRepository<CustomerInteractionEntity, Long> {

    Optional<CustomerInteractionEntity> findByInteractionId(String interactionId);

    Page<CustomerInteractionEntity> findByRelationshipIdOrderByOccurredAtDesc(String relationshipId, Pageable pageable);

    List<CustomerInteractionEntity> findByRelationshipIdOrderByOccurredAtDesc(String relationshipId);

    List<CustomerInteractionEntity> findByCompanyIdOrderByOccurredAtDesc(Long companyId);
}

